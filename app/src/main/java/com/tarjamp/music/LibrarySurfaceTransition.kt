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
    private val parallax=when(sceneProfile){1->1f;2->0f;else->.22f}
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
        val reverse=direction<0
        childHero=if(reverse)oldHero else newHero
        heroAlpha=childHero?.alpha?:1f
        heroChrome=(childHero as? FrameLayout)?.let{if(it.childCount>=3)it.getChildAt(it.childCount-1) else null}
        chromeAlpha=heroChrome?.alpha?:1f
        if(mode!=0)return
        val hero=(if(direction<0)oldHero else newHero) as? MainActivity.LibraryHeroFrame
        if(hero!=null&&hero.hidden>0)return
        val row=if(reverse)newList?.sharedRow(returnKey) else oldList?.sharedRow(selectedKey)
        val from=if(reverse)heroBounds(oldImage,oldHero)?:previousBounds else row?.art?:selectedBounds
        val to=if(reverse)row?.art?:returnBounds else heroBounds(newImage,newHero)
        val bitmap=if(reverse)previous?:row?.bitmap else selected?:row?.bitmap
        if(bitmap!=null&&!bitmap.isRecycled&&visible(from)&&visible(to)){
            val radius=row?.radius?:rowRadius
            cover=LibraryCoverMotion(host,bitmap,from!!,to!!,if(reverse)heroRadius else radius,if(reverse)radius else heroRadius,reverse,if(reverse&&oldImage is MainActivity.HeroImage)0f else .5f,if(!reverse&&newImage is MainActivity.HeroImage)0f else .5f)
            sharedList=if(reverse)newList else oldList
            sharedKey=if(reverse)returnKey else selectedKey
            sharedList?.hideSharedRow(sharedKey,true,false)
            maskedImage=if(reverse)oldImage else newImage
            maskedImageVisibility=maskedImage?.visibility?:View.VISIBLE
            maskedImageAlpha=maskedImage?.alpha?:1f
            maskedImage?.visibility=View.INVISIBLE
            dimmer=(childHero as? FrameLayout)?.let{if(it.childCount>=3)it.getChildAt(1) else null}
            dimAlpha=dimmer?.alpha?:1f
            val startTitle=if(reverse)LibrarySharedTitle.anchor(host,oldTitle) else row?.title
            val endTitle=if(reverse)row?.title else LibrarySharedTitle.anchor(host,newTitle)
            if(startTitle!=null&&endTitle!=null&&startTitle.text==endTitle.text){
                title=LibrarySharedTitle(host,startTitle,endTitle)
                sharedHeaderTitle=if(reverse)oldTitle else newTitle
                headerTitleAlpha=sharedHeaderTitle?.alpha?:1f
                sharedHeaderTitle?.alpha=0f
                sharedList?.hideSharedRow(sharedKey,true,true)
            }
        }
        incoming.bringToFront()
    }
    // Clip both views in their own coordinates to one shared, integer-pixel seam.
    // The full-screen layers no longer need to be blurred or blended together.
    private fun slide(p:Float,reverse:Boolean){
        val width=viewport.width
        val shifted=(width*p+.5f).toInt().coerceIn(0,width)
        val right=if(reverse)horizontalSign>0f else false
        val seam=if(right)shifted else width-shifted
        val depth=if(mode==1)0f else parallax
        val outDistance=if(sceneProfile==2)0 else if(reverse)shifted else (depth*shifted).toInt()
        val inDistance=if(sceneProfile==2)0 else if(reverse)(depth*(width-shifted)).toInt() else width-shifted
        val dx=if(right)outDistance else -outDistance
        val nx=if(right)-inDistance else inDistance
        outgoing.translationX=dx.toFloat()
        incoming.translationX=nx.toFloat()
        outClip.set(if(right)seam-dx else 0,0,if(right)width-dx else seam-dx,outgoing.height)
        inClip.set(if(right)0 else seam-nx,0,if(right)seam-nx else width-nx,incoming.height)
        outgoing.clipBounds=outClip
        incoming.clipBounds=inClip
        outgoing.alpha=1f
        incoming.alpha=1f
    }
    private fun smooth(v:Float):Float {val p=v.coerceIn(0f,1f);return p*p*(3f-2f*p)}
    private fun apply(value:Float){
        progress=if(value.isFinite())NavigationMotion.clamp(value) else progress
        if(!ready||ended)return
        frames++
        val raw=progress
        val p=raw
        val reverse=direction<0
        if(mode==1||sceneProfile==0){
            NativeMotion.dissolve(outgoing,incoming,p,reverse,if(mode==1)0f else .055f)
        }else slide(p,reverse)
        // Header text and controls follow the gesture even on a cold artwork cache.
        val headerProgress=smooth((if(reverse) 1f-raw else raw)/.93f)
        heroChrome?.alpha=chromeAlpha*headerProgress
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
        animation=if(interactive)NativeMotion.tweenFloat(progress,end,(duration*(.28f+.47f*kotlin.math.abs(end-progress))-10*kotlin.math.abs(velocity)).toInt().coerceIn(80,270),update,done)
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
