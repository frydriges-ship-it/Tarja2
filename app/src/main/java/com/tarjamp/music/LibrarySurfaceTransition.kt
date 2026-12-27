package com.tarjamp.music

import android.graphics.Bitmap
import android.graphics.RectF
import android.graphics.Rect
import android.view.View
import android.view.ViewTreeObserver
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import java.util.function.Consumer
import kotlin.math.abs

/**
 * Two live content surfaces, one stationary viewport and dock. A single native
 * progress drives the incoming and outgoing content and the shared cover.
 * Interactive gestures can pause, reverse or finish without rebuilding the old view.
 */
class LibrarySurfaceTransition(
    private val host:FrameLayout,private val viewport:FrameLayout,
    private val outgoing:View,private val incoming:View,
    private val oldHero:View?,private val newHero:View?,
    private val oldImage:ImageView?,private val newImage:ImageView?,
    private val direction:Int,private val sign:Float,private val mode:Int,
    private val interactive:Boolean,private val duration:Int,
    private val selected:Bitmap?,private val selectedBounds:RectF?,
    private val previous:Bitmap?,private val previousBounds:RectF?,private val returnBounds:RectF?,
    private val rowRadius:Float,private val heroRadius:Float,
    private val oldList:NativeLibraryView?,private val newList:NativeLibraryView?,
    private val selectedKey:String?,private val returnKey:String?,
    private val oldTitle:TextView?,private val newTitle:TextView?,private val sceneProfile:Int,
    private val completed:Consumer<Boolean>
) {
    private var ready=false
    private var cachedOutgoing=false
    private val outgoingLayer=outgoing.layerType
    private var ended=false
    private var progress=0f
    private var pending:Pair<Boolean,Float>?=null
    private var listener:ViewTreeObserver.OnPreDrawListener?=null
    private var animation:NativeMotion.Handle?=null
    private var cover:LibraryCoverMotion?=null
    private var title:LibrarySharedTitle?=null
    private var sharedList:NativeLibraryView?=null
    private var sharedKey:String?=null
    private var sharedHeaderTitle:TextView?=null
    private var headerTitleAlpha=1f
    private var maskedImage:ImageView?=null
    private var maskedImageVisibility=View.VISIBLE
    private var maskedImageAlpha=1f
    private var revealedRow=false
    private var frames=0
    private val outClip=Rect()
    private val inClip=Rect()
    private val originalOut=outgoing.clipBounds
    private val originalIn=incoming.clipBounds
    private var horizontalSign=1f
    private var motionLogged=false
    private var childHero:View?=null
    private var dimmer:View?=null
    private var dimAlpha=1f
    private var heroChrome:View?=null
    private var heroAlpha=1f
    private var chromeAlpha=1f
    private var preparedAt=0L
    private val parallax=when(sceneProfile){1->.35f;2->0f;else->.24f}
    private fun bounds(v:View?):RectF? {
        if(v==null||v.width<2||v.height<2)return null
        val root=IntArray(2);val here=IntArray(2);host.getLocationOnScreen(root);v.getLocationOnScreen(here)
        val x=(here[0]-root[0]).toFloat();val y=(here[1]-root[1]).toFloat()
        return RectF(x,y,x+v.width,y+v.height)
    }
    private fun visible(r:RectF?)=r!=null&&r.width()>1&&r.height()>1&&r.top>=0&&r.bottom<=host.height
    private fun heroBounds(image:ImageView?,hero:View?):RectF?{val r=bounds(image)?:return bounds(hero);val h=bounds(hero);if(h!=null&&image is MainActivity.HeroImage&&abs(r.height()-h.height())>2f)return null;if(h!=null&&!r.intersect(h))return null;return r}
    fun start(){
        preparedAt=android.os.SystemClock.uptimeMillis()
        incoming.alpha=0f;outgoing.alpha=1f
        outgoing.bringToFront()
        listener=object:ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw():Boolean {
                if(ended)return true
                listener?.let{if(viewport.viewTreeObserver.isAlive)viewport.viewTreeObserver.removeOnPreDrawListener(it)}
                listener=null
                horizontalSign=if(direction<0&&interactive&&sign<0f)-1f else 1f
                outgoing.bringToFront()
                prepareShared()
                ready=true
                apply(progress)
                android.util.Log.i("TarjaMotion","libraryLive ready=true interactive="+interactive+" shared="+(cover!=null)+" title="+(title!=null)+" readyMs="+(android.os.SystemClock.uptimeMillis()-preparedAt))
                if(!interactive)settle(true,0f)else pending?.let{settle(it.first,it.second)}
                return true
            }
        }
        viewport.viewTreeObserver.addOnPreDrawListener(listener!!)
        viewport.requestLayout();viewport.invalidate()
    }
    private fun prepareShared(){
        // No detached cards or borrowed artwork. The destination owns its poster.
        if(direction<0){
            incoming.alpha=1f
            outgoing.bringToFront()
            // The outgoing page is stationary during a back gesture; cache it
            // only for this transition, not for the lifetime of the screen.
            if(outgoing.isHardwareAccelerated&&outgoingLayer==View.LAYER_TYPE_NONE){
                outgoing.setLayerType(View.LAYER_TYPE_HARDWARE,null)
                cachedOutgoing=true
            }
        }else incoming.bringToFront()
    }
    // The parent is the only clip. Both pages stay at measured size and
    // use one continuous translation; no per-frame rectangular seam.
    private fun slide(p:Float,reverse:Boolean){
        // Stationary canvas; slight depth response follows the hand rather
        // than flying an entire rectangular page across the display.
        NativeMotion.dissolve(outgoing,incoming,p,if(interactive)horizontalSign>=0f else reverse,if(interactive).075f else .025f)
    }
    private fun smooth(v:Float):Float {val p=v.coerceIn(0f,1f);return p*p*(3f-2f*p)}
    private fun apply(value:Float){
        progress=if(value.isFinite())NavigationMotion.clamp(value) else progress
        if(!ready||ended)return
        frames++
        val raw=progress
        val p=raw
        val reverse=direction<0
        if(mode==1){
            NativeMotion.dissolve(outgoing,incoming,p,reverse,0f)
        }else slide(p,reverse)
        // Header controls are already drawn at their final geometry. The page
        // motion is their only animation; avoid a second independent fade.
        heroChrome?.alpha=chromeAlpha
        cover?.let{art->
            val reveal=p>=1f
            val expanded=if(reverse)1f-raw else raw
            val handoff=smooth((expanded-.54f)/.46f)
            dimmer?.alpha=dimAlpha*handoff

            if(handoff>0f){
                maskedImage?.visibility=maskedImageVisibility
                maskedImage?.alpha=maskedImageAlpha*handoff
            }else maskedImage?.visibility=View.INVISIBLE
            if(reverse&&reveal!=revealedRow){
                revealedRow=reveal
                sharedList?.hideSharedRow(sharedKey,!reveal,!reveal&&title!=null)
            }
            art.opacity(if(reveal&&reverse)0f else 1f-handoff)
            art.frame(p)
        };title?.frame(p)
        if(!motionLogged&&p in 0.12f..0.88f){motionLogged=true;android.util.Log.i("TarjaMotion","libraryShared active=true reverse="+reverse+" artwork="+(cover!=null))}

    }
    // Re-grab an already settling interactive scene without recreating either surface.
    fun finishForInput(){
        if(ready&&!ended&&(!interactive||pending!=null))finish(pending?.first?:true,true)
    }
    fun resume():Float {
        if(!interactive||ended||pending==null)return -1f
        animation?.cancel();animation=null;pending=null
        return progress
    }
    fun drag(p:Float){if(interactive&&pending==null&&!ended)apply(p)}
    fun release(commit:Boolean,velocity:Float){
        if(!interactive||ended||pending!=null)return
        val speed=if(velocity.isFinite())velocity.coerceIn(-4f,4f) else 0f
        pending=commit to speed
        if(ready)settle(commit,speed)
    }
    private fun settle(commit:Boolean,velocity:Float){
        val end=if(commit)1f else 0f
        val update=Consumer<Float>{apply(it)}
        val done=Runnable{finish(commit,true)}
        animation?.cancel()
        animation=if(interactive)NativeMotion.settleGesture(progress,end,velocity,update,done)
            else NativeMotion.tweenFloat(progress,end,duration,update,done)
    }
    private fun reset(v:View){v.clipBounds=null;v.alpha=1f;v.translationX=0f;v.translationY=0f;v.scaleX=1f;v.scaleY=1f;v.pivotX=v.width*.5f;v.pivotY=v.height*.5f}
    private fun finish(commit:Boolean,notify:Boolean){
        if(ended)return
        ended=true
        animation?.cancel()
        listener?.let{if(viewport.viewTreeObserver.isAlive)viewport.viewTreeObserver.removeOnPreDrawListener(it)}
        listener=null
        // Commit the winning surface first. The overlay still owns the
        // artwork until the losing surface has been detached.
        val header=maskedImage
        val rowList=sharedList
        val headerTitle=sharedHeaderTitle
        newList?.let{reset(it)};oldList?.let{reset(it)}
        if(cachedOutgoing){outgoing.setLayerType(outgoingLayer,null);cachedOutgoing=false}
        reset(incoming);reset(outgoing);if(commit)outgoing.alpha=0f else incoming.alpha=0f
        outgoing.clipBounds=originalOut
        incoming.clipBounds=originalIn
        childHero?.let{reset(it);it.alpha=heroAlpha};heroChrome?.alpha=chromeAlpha;dimmer?.alpha=dimAlpha
        if(notify)completed.accept(commit)
        // These changes happen synchronously before the next draw.
        header?.visibility=maskedImageVisibility;header?.alpha=maskedImageAlpha
        rowList?.hideSharedRow(null,false,false)
        headerTitle?.alpha=headerTitleAlpha
        cover?.close();cover=null;title?.close();title=null
        android.util.Log.i("TarjaMotion","libraryEnter frames="+frames+" duration="+duration+" committed="+commit)
    }
    fun dispose(){finish(true,false)}
}

