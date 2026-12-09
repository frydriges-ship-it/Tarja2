package com.tarjamp.music

import android.graphics.Bitmap
import android.graphics.RectF
import android.view.View
import android.view.ViewTreeObserver
import android.widget.FrameLayout
import android.widget.ImageView
import java.util.function.Consumer
import kotlin.math.abs

/**
 * Two live content surfaces, one stationary viewport and dock. A single Compose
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
    private val completed:Consumer<Boolean>
) {
    private var ready=false
    private var ended=false
    private var progress=0f
    private var pending:Pair<Boolean,Float>?=null
    private var listener:ViewTreeObserver.OnPreDrawListener?=null
    private var animation:ComposeMotion.Handle?=null
    private var cover:LibraryCoverMotion?=null
    private var oldImageAlpha=1f
    private var newImageAlpha=1f
    private var frames=0
    private fun bounds(v:View?):RectF? {
        if(v==null||v.width<2||v.height<2)return null
        val root=IntArray(2);val here=IntArray(2);host.getLocationOnScreen(root);v.getLocationOnScreen(here)
        val x=(here[0]-root[0]).toFloat();val y=(here[1]-root[1]).toFloat()
        return RectF(x,y,x+v.width,y+v.height)
    }
    private fun visible(r:RectF?)=r!=null&&r.width()>1&&r.height()>1&&r.top>=0&&r.bottom<=host.height
    fun start(){
        oldImageAlpha=oldImage?.alpha?:1f;newImageAlpha=newImage?.alpha?:1f
        incoming.alpha=0f;outgoing.alpha=1f
        outgoing.bringToFront()
        listener=object:ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw():Boolean {
                listener?.let{if(viewport.viewTreeObserver.isAlive)viewport.viewTreeObserver.removeOnPreDrawListener(it)}
                listener=null
                if(ended)return true
                val end=bounds(newHero)
                if(mode==0){
                    if(direction>0&&selected!=null&&visible(selectedBounds)&&visible(end)&&end!!.height()>rowRadius*4){
                        cover=LibraryCoverMotion(host,selected,selectedBounds!!,end,rowRadius,heroRadius,false)
                        newImage?.alpha=0f
                    }else if(direction<0&&previous!=null&&visible(previousBounds)&&visible(returnBounds)&&previousBounds!!.height()>rowRadius*4){
                        cover=LibraryCoverMotion(host,previous,previousBounds,returnBounds!!,heroRadius,rowRadius,true)
                        oldImage?.alpha=oldImageAlpha
                    }
                }
                ready=true
                apply(progress)
                android.util.Log.i("TarjaMotion","libraryLive ready=true interactive="+interactive+" shared="+(cover!=null))
                if(!interactive)settle(true,0f)else pending?.let{settle(it.first,it.second)}
                return true
            }
        }
        viewport.viewTreeObserver.addOnPreDrawListener(listener!!)
        viewport.requestLayout();viewport.invalidate()
    }
    private fun smooth(v:Float):Float {val p=v.coerceIn(0f,1f);return p*p*(3f-2f*p)}
    private fun apply(value:Float){
        progress=value.coerceIn(0f,1f)
        if(!ready||ended)return
        val p=progress
        frames++
        val s=if(direction<0)if(sign<0)-1f else 1f else -1f
        val width=viewport.width.toFloat()
        // The parent is visible continuously during drag, just as on the
        // reference; neither layer contains the persistent bottom controls.
        outgoing.alpha=1f-smooth(p)
        incoming.alpha=smooth(p)
        if(mode==0){
            outgoing.translationX=s*width*.20f*p
            incoming.translationX=-s*width*.25f*(1f-p)
            outgoing.pivotX=if(direction<0)outgoing.width*.1f else outgoing.width*.5f
            outgoing.pivotY=outgoing.height*.2f
            incoming.pivotX=incoming.width*.5f;incoming.pivotY=incoming.height*.2f
            outgoing.scaleX=1f+(if(direction<0)-.12f else .05f)*p;outgoing.scaleY=outgoing.scaleX
            incoming.scaleX=1f+(if(direction<0).04f else -.09f)*(1f-p);incoming.scaleY=incoming.scaleX
        }
        cover?.let{
            it.frame(p)
            if(direction>0)newImage?.alpha=newImageAlpha*smooth((p-.48f)/.32f)
            else oldImage?.alpha=oldImageAlpha*(1f-smooth(p/.30f))
        }
    }
    fun drag(p:Float){if(interactive&&pending==null&&!ended)apply(p)}
    fun release(commit:Boolean,velocity:Float){
        if(!interactive||ended||pending!=null)return
        pending=commit to velocity
        if(ready)settle(commit,velocity)
    }
    private fun settle(commit:Boolean,velocity:Float){
        val end=if(commit)1f else 0f
        val update=Consumer<Float>{apply(it)}
        val done=Runnable{finish(commit,true)}
        animation=if(interactive)ComposeMotion.springFloat(progress,end,velocity,update,done)
            else ComposeMotion.tweenFloat(progress,end,duration,update,done)
    }
    private fun reset(v:View){v.alpha=1f;v.translationX=0f;v.translationY=0f;v.scaleX=1f;v.scaleY=1f;v.pivotX=v.width*.5f;v.pivotY=v.height*.5f}
    private fun finish(commit:Boolean,notify:Boolean){
        if(ended)return
        ended=true
        animation?.cancel()
        listener?.let{if(viewport.viewTreeObserver.isAlive)viewport.viewTreeObserver.removeOnPreDrawListener(it)}
        listener=null;cover?.close();cover=null
        oldImage?.alpha=oldImageAlpha;newImage?.alpha=newImageAlpha
        reset(outgoing);reset(incoming)
        android.util.Log.i("TarjaMotion","libraryEnter frames="+frames+" duration="+duration+" committed="+commit)
        if(notify)completed.accept(commit)
    }
    fun dispose(){finish(true,false)}
}
