package com.tarjamp.music

import android.graphics.RectF
import android.graphics.Rect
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
        var clippedViewport:View?=null
        var previousClip:Rect?=null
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
    // Retain a common stationary shell even when the mini player changes height.
    private fun stableChrome(s:Scene):Boolean {
        val oldBody=s.outgoing?:return false
        val newBody=s.incoming?:return false
        val oldViewport=oldBody.parent as? View?:return false
        val newViewport=newBody.parent as? View?:return false
        val oldRoot=oldViewport.parent as? ViewGroup?:return false
        if(oldRoot.parent!==s.old)return false
        s.oldBackground=s.old.background;s.old.background=null
        fun hide(v:View){s.hiddenChrome.add(v to v.visibility);v.visibility=View.INVISIBLE}
        for(i in 0 until s.old.childCount){val v=s.old.getChildAt(i);if(v!==oldRoot)hide(v)}
        for(i in 0 until oldRoot.childCount){val v=oldRoot.getChildAt(i);if(v!==oldViewport)hide(v)}
        // The retiring content is clipped to the new viewport: never obscure its controls.
        val a=IntArray(2);val b=IntArray(2);oldViewport.getLocationInWindow(a);newViewport.getLocationInWindow(b)
        s.clippedViewport=oldViewport;s.previousClip=oldViewport.clipBounds
        val dockTop=IntArray(2);val newDock=dock(s.current,newBody);if(newDock!=null)newDock.getLocationInWindow(dockTop)
        val lower=if(newDock!=null)minOf(b[1]+newViewport.height,dockTop[1]) else b[1]+newViewport.height
        val clip=Rect(0,(b[1]-a[1]).coerceAtLeast(0),oldViewport.width,(lower-a[1]).coerceIn(0,oldViewport.height))
        if(clip.bottom<clip.top)clip.bottom=clip.top
        oldViewport.clipBounds=clip
        s.stableChrome=true;s.current.alpha=1f;s.old.alpha=1f
        return true
    }
    private fun prepare(s:Scene) {
        s.incoming=content(s.current);s.outgoing=content(s.old)
        // Keep equal-sized docks stationary. No morph sprites or page shrinking.
        stableChrome(s)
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
        val q=if(s.interactive)p else smooth(p)
        val old:View=if(s.stableChrome)s.outgoing?:s.old else s.old
        val current:View=if(s.stableChrome)s.incoming?:s.current else s.current
        old.scaleX=1f;old.scaleY=1f;current.scaleX=1f;current.scaleY=1f
        if(s.stableChrome){s.old.alpha=1f;s.current.alpha=1f;s.old.bringToFront()}
        if(s.interactive){
            old.alpha=1f;current.alpha=1f
            val distance=if(s.vertical)old.height.toFloat() else container.width.toFloat()
            val travel=if(s.back)sign else -sign
            val out=if(s.back)travel*distance*q else -travel*distance*q
            val inc=if(s.back)-travel*distance*(1f-q) else travel*distance*(1f-q)
            old.translationX=if(s.vertical)0f else out;old.translationY=if(s.vertical)out else 0f
            current.translationX=if(s.vertical)0f else inc;current.translationY=if(s.vertical)inc else 0f
        }else{
            // A short, continuous content handoff, rather than a second full window sliding over the first.
            // Non-overlapping opacity envelopes avoid duplicate text and artwork.
            val exit=(q/.66f).coerceIn(0f,1f)
            val enter=((q-.22f)/.78f).coerceIn(0f,1f)
            val distance=if(s.mode==1)0f else host.dp(if(s.vertical)18f else 12f).toFloat()
            val direction=if(s.back)-1f else 1f
            old.alpha=1f-smooth(exit);current.alpha=smooth(enter)
            old.translationX=if(s.vertical)0f else -direction*distance*exit
            current.translationX=if(s.vertical)0f else direction*distance*(1f-enter)
            old.translationY=if(s.vertical)-direction*distance*exit else 0f
            current.translationY=if(s.vertical)direction*distance*(1f-enter) else 0f
        }
        if(!s.stableChrome)s.old.bringToFront()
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
        s.clippedViewport?.clipBounds=s.previousClip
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
