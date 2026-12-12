package com.tarjamp.music

import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.FrameMetrics
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.view.Window
import android.widget.FrameLayout
import android.widget.LinearLayout
import java.util.function.Consumer
import kotlin.math.max

/**
 * Stable surface compositor. All native content share
 * one Jetpack native animation clock, with no AndroidView reparenting.
 */
class NativeNavigation(private val host: MainActivity, private val container: FrameLayout) {
    private data class Release(val commit:Boolean,val velocity:Float)
    private class Scene(
        val current:FrameLayout,val old:FrameLayout,val back:Boolean,val vertical:Boolean,
        val mode:Int,val duration:Int,val art:MainActivity.ArtMorph?,val target:View?,
        val interactive:Boolean,val sign:Float,val library:Boolean
    ) {
        var progress=0f
        var ready=false
        var release:Release?=null
        var motion:NativeMotion.Handle?=null
        var preDraw:ViewTreeObserver.OnPreDrawListener?=null
        var incoming:View?=null
        var outgoing:View?=null
        var morph:MainActivity.MorphArt?=null
        var source:View?=null
        var sourceAlpha=1f
        var end:View?=null
        var endAlpha=1f
        var oldBackground:Drawable?=null
        var isolated=false
        var stableChrome=false
        var sharedVertical=false
        val hiddenChrome=mutableListOf<Pair<View,Int>>()
        var incomingList:View?=null
        var outgoingList:View?=null
    }
    private var active:Scene?=null
    private val metrics=FrameProbe(host)
    private fun mount(v:FrameLayout) {
        if(v.parent===container)return
        (v.parent as? ViewGroup)?.removeView(v)
        container.addView(v,FrameLayout.LayoutParams(-1,-1))
    }
    private fun retain(v:FrameLayout) {
        mount(v)
        for(i in container.childCount-1 downTo 0)if(container.getChildAt(i)!==v)container.removeViewAt(i)
        reset(v)
    }
    fun present(current:FrameLayout,outgoing:FrameLayout?,back:Boolean,vertical:Boolean,
                mode:Int,duration:Int,art:MainActivity.ArtMorph?,target:View?,interactive:Boolean,sign:Float,library:Boolean) {
        active?.let { complete(it,true,false) }
        val old=outgoing?.takeIf{it!==current && it.parent===container && it.width>0}
        if(old==null || mode==2) {
            retain(current)
            host.screenAnimating=false
            return
        }
        val s=Scene(current,old,back,vertical,mode,duration,art,target,interactive,sign,library && !vertical)
        active=s
        host.screenAnimating=true
        current.alpha=0f
        mount(current)
        // Keep the old surface in front until the new one has actually been laid out.
        old.bringToFront()
        val observer=container.viewTreeObserver
        val listener=object:ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw():Boolean {
                if(container.viewTreeObserver.isAlive)container.viewTreeObserver.removeOnPreDrawListener(this)
                s.preDraw=null
                if(active===s) prepare(s)
                return true
            }
        }
        s.preDraw=listener
        observer.addOnPreDrawListener(listener)
        container.requestLayout()
        container.invalidate()
    }
    private fun content(page:FrameLayout):View? {
        (page.tag as? View)?.let{return it}
        for(i in 0 until page.childCount) {
            val root=page.getChildAt(i) as? LinearLayout ?: continue
            for(j in 0 until root.childCount) {
                val child=root.getChildAt(j)
                if((child.layoutParams as? LinearLayout.LayoutParams)?.weight?.let{it>0f}==true)return child
            }
        }
        return null
    }
    private fun reset(v:View?) {
        if(v==null)return
        v.alpha=1f;v.translationX=0f;v.translationY=0f;v.scaleX=1f;v.scaleY=1f
        v.pivotX=v.width*.5f;v.pivotY=v.height*.5f
    }
    private fun anchor(v:View?,rect:RectF?) {
        if(v==null)return
        v.pivotX=v.width*.5f;v.pivotY=v.height*.45f
        if(rect!=null) {
            val root=IntArray(2);val here=IntArray(2)
            container.getLocationOnScreen(root);v.getLocationOnScreen(here)
            v.pivotX=(rect.centerX()+root[0]-here[0]).coerceIn(0f,v.width.toFloat())
            v.pivotY=(rect.centerY()+root[1]-here[1]).coerceIn(0f,v.height.toFloat())
        }
    }
    // The library has one stationary background and dock. Only the list
    // moves; header and banner stay in their own fixed coordinate system.
    private fun listContent(body:View?):View? {
        val column=body as? LinearLayout ?: return null
        for(i in column.childCount-1 downTo 0) {
            val child=column.getChildAt(i)
            val lp=child.layoutParams as? LinearLayout.LayoutParams
            if(lp!=null && lp.weight>0f)return child
        }
        return null
    }
    private fun isolateLibrary(s:Scene) {
        s.isolated=true
        s.oldBackground=s.old.background
        s.old.background=null
        val root=(s.outgoing?.parent as? View)?.parent as? LinearLayout
        if(root!=null) {
            val viewport=s.outgoing?.parent
            for(i in 0 until root.childCount) {
                val child=root.getChildAt(i)
                if(child!==viewport) {
                    s.hiddenChrome.add(child to child.visibility)
                    child.visibility=View.INVISIBLE
                }
            }
        }
        s.incomingList=listContent(s.incoming)
        s.outgoingList=listContent(s.outgoing)
        val focus=s.art?.takeIf{it.destination==2}?.from
        anchor(s.outgoingList,if(s.back)null else focus)
        anchor(s.incomingList,if(s.back)focus else null)
        s.current.alpha=1f
        s.old.alpha=1f
        s.old.bringToFront()
    }
    // Only keep the dock stationary when both pages actually have a dock
    // of identical measured size and position. Never touch shared art or
    // the dedicated library transition.
    private fun dock(page:FrameLayout,body:View?):View? {
        val viewport=body?.parent as? View ?: return null
        val root=viewport.parent as? LinearLayout ?: return null
        if(root.parent!==page)return null
        val index=root.indexOfChild(viewport)
        if(index<0||index+1>=root.childCount)return null
        return root.getChildAt(index+1).takeIf{it.visibility==View.VISIBLE&&it.width>0&&it.height>0}
    }
    private fun stableChrome(s:Scene):Boolean {
        if(s.vertical||s.library||s.art!=null||s.mode!=0||!host.designFlag("stableScreenDock",true))return false
        val oldDock=dock(s.old,s.outgoing)?:return false
        val newDock=dock(s.current,s.incoming)?:return false
        if(oldDock.width!=newDock.width||oldDock.height!=newDock.height||oldDock.left!=newDock.left||oldDock.top!=newDock.top)return false
        s.oldBackground=s.old.background;s.old.background=null
        s.hiddenChrome.add(oldDock to oldDock.visibility);oldDock.visibility=View.INVISIBLE
        s.stableChrome=true;s.current.alpha=1f;s.old.alpha=1f
        return true
    }
    private fun prepare(s:Scene) {
        s.incoming=content(s.current);s.outgoing=content(s.old)
        val focus=s.art?.takeIf{it.destination==2}?.from
        if(s.library && s.incoming!=null && s.outgoing!=null) isolateLibrary(s)
        else if(s.interactive && stableChrome(s)) { anchor(s.outgoing,null);anchor(s.incoming,null) }
        else if(!s.vertical){anchor(s.outgoing,if(s.back)null else focus);anchor(s.incoming,if(s.back)focus else null)}
        val art=s.art
        val target=s.target
        if(s.mode==0 && art!=null && art.destination!=2 && art.bitmap!=null && target!=null && target.visibility==View.VISIBLE && target.width>1 && target.height>1) {
            val end=host.screenRect(target)
            if(end.width()>1 && end.height()>1) {
                val radius=host.sharedRadius(target)
                val drawing=MainActivity.MorphArt(art.bitmap,art.from,end,art.radius,radius)
                drawing.setBounds(0,0,container.width,container.height)
                s.morph=drawing
                s.sharedVertical=s.vertical
                s.source=art.source;s.sourceAlpha=art.source?.alpha?:1f
                art.source?.alpha=0f
                s.end=target;s.endAlpha=target.alpha;target.alpha=0f
                container.overlay.add(drawing)
            }
        }
        s.ready=true
        if(s.sharedVertical)s.current.bringToFront()
        else if(s.isolated || s.stableChrome || s.back || s.mode==1)s.old.bringToFront() else s.current.bringToFront()
        metrics.begin()
        apply(s,s.progress)
        if(!s.interactive) settle(s,Release(true,0f)) else s.release?.let{settle(s,it)}
    }
    fun resume():Float {
        val s=active?:return -1f
        if(!s.interactive||s.release==null)return -1f
        s.motion?.cancel();s.motion=null;s.release=null
        return s.progress
    }
    fun drag(fraction:Float) {
        val s=active?:return
        if(s.interactive && s.release==null)apply(s,fraction)
    }
    fun release(commit:Boolean,velocity:Float) {
        val s=active?:return
        if(!s.interactive || s.release!=null)return
        val r=Release(commit,if(velocity.isFinite())velocity.coerceIn(-4f,4f) else 0f)
        Log.i("TarjaMotion","gestureRelease fraction="+s.progress+" commit="+commit+" velocity="+r.velocity)
        s.release=r
        if(s.ready)settle(s,r)
    }
    private fun smooth(v:Float):Float {
        val p=v.coerceIn(0f,1f)
        return p*p*(3f-2f*p)
    }
    private fun apply(s:Scene,value:Float) {
        val p=if(value.isFinite())value.coerceIn(0f,1f) else s.progress
        s.progress=p
        if(!s.ready)return
        val sign=if(s.sign!=0f) s.sign else 1f
        val density=host.resources.displayMetrics.density
        fun move(v:View?,x:Float,y:Float,scale:Float) {
            if(v==null)return
            v.translationX=x;v.translationY=y;v.scaleX=scale;v.scaleY=scale
        }
        if(!s.interactive && !s.isolated && s.morph==null && s.mode==0) {
            // Opaque push: the entering stage covers the departing one without double text or artwork.
            val q=smooth(p)
            s.old.alpha=1f;s.current.alpha=1f
            s.outgoing?.alpha=1f;s.incoming?.alpha=1f
            val travel=if(s.vertical)container.height.toFloat() else container.width.toFloat()
            if(s.back){s.old.bringToFront();move(s.old,if(s.vertical)0f else travel*q,if(s.vertical)travel*q else 0f,1f);move(s.current,if(s.vertical)0f else -travel*.12f*(1f-q),if(s.vertical)-travel*.12f*(1f-q) else 0f,1f)}
            else{s.current.bringToFront();move(s.current,if(s.vertical)0f else travel*(1f-q),if(s.vertical)travel*(1f-q) else 0f,1f);move(s.old,if(s.vertical)0f else -travel*.12f*q,if(s.vertical)-travel*.12f*q else 0f,1f)}
            return
        }
        if(s.stableChrome) {
            val width=container.width.toFloat()
            val distance=if(s.interactive) width*.72f else 26f*density
            val outAlpha=1f-smooth(p)
            val inAlpha=1f
            move(s.outgoing,if(s.back)sign*distance*p else -distance*.38f*p,0f,1f-.035f*p)
            move(s.incoming,if(s.back)-sign*distance*.16f*(1f-p) else distance*(1f-p),0f,.97f+.03f*p)
            s.outgoing?.alpha=outAlpha;s.incoming?.alpha=inAlpha
            return
        }
        if(s.isolated) {
            // Fade through, never blend two sets of text, artwork or controls.
            // There is no translation, scaling or translucency on either page.
            val cut=.42f
            val outP=(p/cut).coerceIn(0f,1f)
            val inP=((p-cut)/(1f-cut)).coerceIn(0f,1f)
            s.outgoing?.alpha=1f-smooth(outP)
            s.incoming?.alpha=smooth(inP)
            if(s.mode==0) {
                if(s.back) {
                    val distance=if(s.interactive)container.width*.42f else 32f*density
                    move(s.outgoingList,sign*distance*p,0f,1f-.045f*outP)
                    move(s.incomingList,-sign*18f*density*(1f-inP),0f,1f+.055f*(1f-inP))
                } else {
                    move(s.outgoingList,-12f*density*outP,0f,1f+.055f*outP)
                    move(s.incomingList,18f*density*(1f-inP),0f,.945f+.055f*inP)
                }
            }
            return
        }
        if(s.sharedVertical){
            val d=if(s.interactive)container.height*.34f else 42f*density
            // Keep an opaque base even for artwork Drawables that ignore setAlpha.
            // One page-level compositing alpha, independent body geometry, one cover sprite.
            s.old.alpha=1f;s.current.alpha=smooth(p)
            s.outgoing?.alpha=1f;s.incoming?.alpha=1f
            move(s.outgoing,0f,(if(s.back)sign*d else -d*.14f)*p,1f)
            move(s.incoming,0f,(if(s.back)-sign*d*.14f else (if(s.interactive)-sign else 1f)*d)*(1f-p),1f)
            s.morph?.let{it.progress=p;it.invalidateSelf()}
            return
        }
        if(s.mode==0) {
            if(s.vertical) {
                val distance=if(s.interactive)container.height*.34f else 48f*density
                if(s.back) {
                    move(s.outgoing,0f,sign*distance*p,1f)
                    move(s.incoming,0f,-sign*12f*density*(1f-p),1f)
                } else {
                    move(s.outgoing,0f,-20f*density*p,1f)
                    move(s.incoming,0f,(if(s.sign!=0f)-s.sign else 1f)*distance*(1f-p),1f)
                }
            } else if(s.back) {
                val x=if(s.interactive)container.width*.42f*p else 22f*density*p
                move(s.outgoing,sign*x,0f,1f-.045f*p)
                move(s.incoming,-sign*12f*density*(1f-p),0f,1f+.045f*(1f-p))
            } else {
                move(s.outgoing,-10f*density*p,0f,1f+.035f*p)
                move(s.incoming,22f*density*(1f-p),0f,.965f+.035f*p)
            }
        }
        val alpha=if(s.sharedVertical) smooth((p-.08f)/.84f) else if(s.vertical || s.mode==1)smooth(p) else smooth((p-.12f)/.72f)
        if(s.back || s.mode==1) {s.old.alpha=1f-alpha;s.current.alpha=1f}
        else {s.old.alpha=1f;s.current.alpha=alpha}
        s.morph?.let{it.progress=p;it.invalidateSelf()}
    }
    private fun settle(s:Scene,r:Release) {
        if(active!==s)return
        s.motion?.cancel()
        val end=if(r.commit)1f else 0f
        val update=Consumer<Float>{if(active===s)apply(s,it)}
        val done=Runnable{if(active===s)complete(s,r.commit,true)}
        if(s.interactive) s.motion=NativeMotion.settleGesture(s.progress,end,r.velocity,update,done)
        else s.motion=NativeMotion.tweenFloat(s.progress,end,if(s.vertical)s.duration.coerceIn(120,600) else if(s.library)(s.duration*.78f).toInt().coerceIn(100,480) else s.duration.coerceIn(240,550),update,done)
    }
    private fun complete(s:Scene,commit:Boolean,notify:Boolean) {
        if(active!==s)return
        active=null
        s.motion?.cancel()
        s.preDraw?.let{if(container.viewTreeObserver.isAlive)container.viewTreeObserver.removeOnPreDrawListener(it)}
        s.source?.alpha=s.sourceAlpha;s.end?.alpha=s.endAlpha
        s.morph?.let{container.overlay.remove(it)}
        reset(s.incomingList);reset(s.outgoingList)
        reset(s.incoming);reset(s.outgoing);reset(s.old);reset(s.current)
        if(s.isolated||s.stableChrome) {
            s.old.background=s.oldBackground
            s.hiddenChrome.forEach{(view,visibility)->view.visibility=visibility}
        }
        retain(if(commit)s.current else s.old)
        metrics.finish()
        if(notify&&!host.destroyed)host.motionFinished(!commit)
    }
    fun beginLibraryProbe(){metrics.finish();metrics.begin()}
    fun finishLibraryProbe(){metrics.finish()}
    fun dispose() {active?.let{complete(it,true,false)};metrics.close()}

    /** Local frame timing for real-device logcat profiling, not a claim of 120 fps. */
    private class FrameProbe(private val h: MainActivity) {
        private var active = false
        private var frames = 0
        private var slow = 0
        private var maxNs = 0L
        private var budgetNs = 16_666_667L
        private var totalNs = 0L
        private var worstCount = 0
        private var lost = 0
        private val listener = Window.OnFrameMetricsAvailableListener { _, data, dropped ->
            if (active) {
                val ns = data.getMetric(FrameMetrics.TOTAL_DURATION)
                if (ns > 0) {
                    frames++; maxNs = max(maxNs, ns);totalNs+=ns
                    if (ns > budgetNs) slow++
                    if(ns>budgetNs*2)worstCount++
                }
                lost += dropped
            }
        }
        init { h.window.addOnFrameMetricsAvailableListener(listener, Handler(Looper.getMainLooper())) }
        fun begin() { frames=0;slow=0;maxNs=0;lost=0;totalNs=0;worstCount=0;budgetNs=(1_000_000_000.0 / h.windowManager.defaultDisplay.refreshRate.coerceAtLeast(30f)).toLong();active=true }
        fun finish() {
            if (!active) return
            active=false
            Log.i("TarjaMotion","frames=$frames overBudget=$slow severe=$worstCount avgMs="+(if(frames==0)0.0 else totalNs/frames/1e6)+" maxMs="+maxNs/1e6+" budgetMs="+budgetNs/1e6+" droppedMetrics=$lost")
        }
        fun close() { finish(); h.window.removeOnFrameMetricsAvailableListener(listener) }
    }
}
