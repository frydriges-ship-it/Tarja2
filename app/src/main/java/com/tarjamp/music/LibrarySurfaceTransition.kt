package com.tarjamp.music

import android.graphics.Bitmap
import android.graphics.RectF
import android.graphics.Rect
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.view.View
import android.view.ViewGroup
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
    private val frame=NavigationMotion.Frame()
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
    private var layoutAttempts=0
    private var parentPivotX=0f
    private var parentPivotY=0f
    private var childPivotX=0f
    private var childPivotY=0f
    private var horizontalSign=1f
    private var motionLogged=false
    private data class Piece(val view:View,val alpha:Float,val pivotX:Float,val pivotY:Float)
    private val childPieces=mutableListOf<Piece>()
    private var childHero:View?=null
    private var heroChrome:View?=null
    private var heroAlpha=1f
    private var chromeAlpha=1f
    private var sharedLanded=false
    private val landing=.90f
    private var sourceAnchor:RectF?=null
    private var preparedAt=0L
    // Scene geometry is chosen once; all layers still follow the same gesture fraction.
    private val scene=when(sceneProfile){1->floatArrayOf(.16f,.22f,.84f,.44f,.56f);2->floatArrayOf(.08f,.52f,.94f,.78f,.72f);else->floatArrayOf(.30f,.36f,.68f,.58f,.88f)}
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
    private val blurCache=HashMap<Int,RenderEffect>()
    private var oldBlur=-1
    private var newBlur=-1
    private fun blur(v:View,amount:Float,old:Boolean){
        if(Build.VERSION.SDK_INT<31)return
        val step=(amount*4f).toInt().coerceIn(0,4)
        if((if(old)oldBlur else newBlur)==step)return
        if(old)oldBlur=step else newBlur=step
        v.setRenderEffect(if(step==0)null else blurCache.getOrPut(step){
            val radius=step*2.5f*host.resources.displayMetrics.density
            RenderEffect.createBlurEffect(radius,radius,Shader.TileMode.CLAMP)
        })
    }
    private fun prepareShared(){
        if(mode!=0)return
        val reverse=direction<0
        val row=if(reverse)newList?.sharedRow(returnKey) else oldList?.sharedRow(selectedKey)
        val from=if(reverse)heroBounds(oldImage,oldHero)?:previousBounds else row?.art?:selectedBounds
        val to=if(reverse)row?.art?:returnBounds else heroBounds(newImage,newHero)
        val bitmap=if(reverse)previous?:row?.bitmap else selected?:row?.bitmap
        if(bitmap!=null&&!bitmap.isRecycled&&visible(from)&&visible(to)){
            cover=LibraryCoverMotion(host,bitmap,from!!,to!!,if(reverse)heroRadius else rowRadius,if(reverse)rowRadius else heroRadius,reverse,if(reverse&&oldImage is MainActivity.HeroImage)0f else .5f,if(!reverse&&newImage is MainActivity.HeroImage)0f else .5f)
            sharedList=if(reverse)newList else oldList
            sharedKey=if(reverse)returnKey else selectedKey
            sharedList?.hideSharedRow(sharedKey,true,false)
            maskedImage=if(reverse)oldImage else newImage
            maskedImageVisibility=maskedImage?.visibility?:View.VISIBLE
            maskedImageAlpha=maskedImage?.alpha?:1f
            maskedImage?.visibility=View.INVISIBLE
            childHero=if(reverse)oldHero else newHero
            heroChrome=(childHero as? FrameLayout)?.let{if(it.childCount>=3)it.getChildAt(it.childCount-1) else null}
            chromeAlpha=heroChrome?.alpha?:1f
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
        outgoing.pivotX=outgoing.width*.5f;outgoing.pivotY=outgoing.height*.35f
        incoming.pivotX=incoming.width*.5f;incoming.pivotY=incoming.height*.35f
    }
    private fun smooth(v:Float):Float {val p=v.coerceIn(0f,1f);return p*p*(3f-2f*p)}
    private fun apply(value:Float){
        progress=if(value.isFinite())NavigationMotion.clamp(value) else progress
        if(!ready||ended)return
        frames++
        val raw=progress
        val p=if(cover!=null)(raw/.88f).coerceIn(0f,1f) else raw
        val reverse=direction<0
        // Both directions use the same normalized transition, reversed on back.
        // The shared artwork is a separate overlay in window coordinates.
        outgoing.translationX=0f;outgoing.translationY=0f
        incoming.translationX=0f;incoming.translationY=0f
        outgoing.alpha=1f-smooth((p/.72f).coerceIn(0f,1f))
        incoming.alpha=smooth(((p-.10f)/.90f).coerceIn(0f,1f))
        val outScale=if(mode==1)1f else if(reverse)1f+.055f*p else 1f-.055f*p
        val inScale=if(mode==1)1f else if(reverse).945f+.055f*p else 1.055f-.055f*p
        outgoing.scaleX=outScale;outgoing.scaleY=outScale
        incoming.scaleX=inScale;incoming.scaleY=inScale
        if(mode==0){blur(outgoing,0f,true);blur(incoming,if(p<.34f)(1f-p/.34f)*.65f else 0f,false)}
        cover?.let{art->
            val reveal=raw>=.88f
            if(!reverse){maskedImage?.visibility=if(reveal)maskedImageVisibility else View.INVISIBLE;art.opacity(if(reveal)0f else 1f);heroChrome?.alpha=chromeAlpha*smooth((raw-.88f)/.12f)}
            else {heroChrome?.alpha=chromeAlpha*(1f-smooth(raw/.18f));if(reveal!=revealedRow){revealedRow=reveal;sharedList?.hideSharedRow(sharedKey,!reveal,!reveal&&title!=null)};art.opacity(if(reveal)0f else 1f)}
            art.frame(p)
        };title?.frame(p)
        if(!motionLogged&&p in 0.12f..0.88f){motionLogged=true;android.util.Log.i("TarjaMotion","libraryShared active=true reverse="+reverse+" artwork="+(cover!=null))}

    }
    // Re-grab an already settling interactive scene without recreating either surface.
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
    private fun reset(v:View){if(Build.VERSION.SDK_INT>=31)v.setRenderEffect(null);v.clipBounds=null;v.alpha=1f;v.translationX=0f;v.translationY=0f;v.scaleX=1f;v.scaleY=1f;v.pivotX=v.width*.5f;v.pivotY=v.height*.5f}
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
        for(piece in childPieces){
            val v=piece.view
            reset(v);v.alpha=piece.alpha;v.pivotX=piece.pivotX;v.pivotY=piece.pivotY
        }
        childHero?.let{reset(it);it.alpha=heroAlpha};heroChrome?.alpha=chromeAlpha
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
