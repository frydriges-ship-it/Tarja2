package com.tarjamp.music

import android.graphics.RectF
import android.graphics.Rect
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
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
        val frame=NavigationMotion.Frame()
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
        var heroChrome:View?=null
        var heroChromeAlpha=1f
        var oldBackground:Drawable?=null
        var isolated=false
        var stableChrome=false
        var clippedViewport:View?=null
        var previousClip:Rect?=null
        var sharedVertical=false
        var playerReveal=false
        var revealAnchor=0f
        var oldBlur=-1;var newBlur=-1
        val blurCache=HashMap<Int,RenderEffect>()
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
        if(Build.VERSION.SDK_INT>=31)v.setRenderEffect(null);v.clipBounds=null;v.alpha=1f;v.translationX=0f;v.translationY=0f;v.scaleX=1f;v.scaleY=1f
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
        s.playerReveal=s.vertical&&(host.page=="player"||s.outgoing?.let{it is LinearLayout&&it.childCount>0&&it.getChildAt(0) is MainActivity.PlayerColumn}==true)
        if(s.playerReveal){val base=if(s.back)s.current else s.old;val content=if(s.back)s.incoming else s.outgoing;val dock=dock(base,content);val loc=IntArray(2);val origin=IntArray(2);container.getLocationOnScreen(origin);val mini=(dock as? ViewGroup)?.getChildAt(0);if(mini!=null&&mini.visibility==View.VISIBLE){mini.getLocationOnScreen(loc);s.revealAnchor=(loc[1]-origin[1]).toFloat()}else{s.revealAnchor=container.height-host.dp(100f).toFloat()};s.revealAnchor=s.revealAnchor.coerceIn(0f,container.height.toFloat());s.current.alpha=1f;s.old.alpha=1f}
        else if(dock(s.old,s.outgoing)!=null&&dock(s.current,s.incoming)!=null)stableChrome(s)
        val art=s.art
        val target=s.target
        val bitmap=art?.bitmap
        if(s.mode==0&&art!=null&&bitmap!=null&&!bitmap.isRecycled&&target!=null&&target.width>1&&target.height>1){
            val to=host.screenRect(target)
            if(art.from.width()>1&&art.from.height()>1&&to.width()>1&&to.height()>1){
                val morph=MainActivity.MorphArt(bitmap,art.from,to,art.radius,host.sharedRadius(target))
                morph.startCrop=if(art.source is MainActivity.HeroImage)0f else .5f
                morph.startHero=art.source is MainActivity.HeroImage
                morph.endCrop=if(target is MainActivity.HeroImage)0f else .5f
                morph.endHero=target is MainActivity.HeroImage
                val hero=(if(morph.endHero)target.parent else if(morph.startHero)art.source?.parent else null) as? FrameLayout
                s.heroChrome=hero?.let{if(it.childCount>=3)it.getChildAt(it.childCount-1) else null};s.heroChromeAlpha=s.heroChrome?.alpha?:1f
                morph.setBounds(0,0,container.width,container.height)
                s.morph=morph;container.overlay.add(morph)
                s.source=art.source;s.sourceAlpha=art.source?.alpha?:1f;art.source?.alpha=0f
                s.end=target;s.endAlpha=target.alpha;target.alpha=0f
            }
        }
        s.ready=true
        if(s.art?.destination==2||s.art?.destination==5)s.current.bringToFront()
        else if(s.vertical&&!s.back)s.current.bringToFront()
        else if(s.vertical)s.old.bringToFront()
        else if(s.sharedVertical)s.current.bringToFront()
        else if(s.isolated || s.stableChrome || s.back || s.mode==1 || !s.interactive)s.old.bringToFront() else s.current.bringToFront()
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
        s.progress=if(value.isFinite())NavigationMotion.clamp(value) else s.progress
        if(!s.ready)return
        val old:View=if(s.stableChrome)s.outgoing?:s.old else s.old
        val current:View=if(s.stableChrome)s.incoming?:s.current else s.current
        val f=s.frame
        if(s.playerReveal){
            val p=s.progress
            val expanded=if(s.back)1f-p else p
            val pane=if(s.back)s.old else s.current
            val content=if(s.back)s.outgoing else s.incoming
            val height=container.height.toFloat()
            val top=s.revealAnchor*(1f-expanded)
            val bottom=s.revealAnchor+(height-s.revealAnchor)*expanded
            pane.clipBounds=Rect(0,top.toInt(),container.width,bottom.toInt().coerceAtLeast(top.toInt()))
            content?.translationY=top
            pane.alpha=1f
            s.morph?.let{
                it.progress=p
                it.invalidateSelf()
                val cover=if(s.back)s.source else s.end
                (cover as? CoverCarousel)?.reflectionLayer?.invalidate()
            }
            return
        }
        val artist=s.art?.destination==2||s.art?.destination==5
        if(artist){
            val raw=s.progress
            val p=if(s.morph!=null)(raw/.88f).coerceIn(0f,1f) else raw
            old.alpha=1f-smooth(p);current.alpha=smooth(p)

            if(Build.VERSION.SDK_INT>=31){
                val ob=0;val nb=if(p<.34f)((1f-p/.34f)*2).toInt().coerceIn(0,2) else 0
                fun effect(k:Int):RenderEffect?=if(k==0)null else s.blurCache.getOrPut(k){val radius=host.dp(k*2f).toFloat();RenderEffect.createBlurEffect(radius,radius,Shader.TileMode.CLAMP)}
                if(ob!=s.oldBlur){s.oldBlur=ob;old.setRenderEffect(effect(ob))}
                if(nb!=s.newBlur){s.newBlur=nb;current.setRenderEffect(effect(nb))}
            }
            s.morph?.let{it.progress=p;val reveal=raw>=.88f;it.setAlpha(if(reveal)0 else 255);s.end?.alpha=if(reveal)s.endAlpha else 0f;s.heroChrome?.alpha=s.heroChromeAlpha*(if(s.back)1f-smooth(raw/.18f) else smooth((raw-.88f)/.12f));it.invalidateSelf()}
            return
        }
        if(s.vertical&&s.stableChrome){val p=smooth(s.progress);f.oldAlpha=1f-p;f.newAlpha=p;f.oldX=0f;f.newX=0f;f.oldY=0f;f.newY=0f;val a=1f-.035f*p;val b=.965f+.035f*p;old.scaleX=a;old.scaleY=a;current.scaleX=b;current.scaleY=b}
        else if(s.vertical)NavigationMotion.player(f,s.progress,container.height.toFloat(),s.back)
        else if(s.interactive&&s.stableChrome)NavigationMotion.drag(f,s.progress,container.width.toFloat(),s.sign)
        else NavigationMotion.enter(f,s.progress,if(s.mode==1)0f else host.dp(64f).toFloat(),s.back)
        old.alpha=f.oldAlpha;current.alpha=f.newAlpha
        old.translationX=f.oldX;old.translationY=f.oldY
        current.translationX=f.newX;current.translationY=f.newY
        s.morph?.let{it.progress=s.progress;it.invalidateSelf()}
    }

    private fun settle(s:Scene,r:Release) {
        if(active!==s)return
        s.motion?.cancel()
        val end=if(r.commit)1f else 0f
        val update=Consumer<Float>{if(active===s)apply(s,it)}
        val done=Runnable{if(active===s)complete(s,r.commit,true)}
        if(s.interactive) s.motion=NativeMotion.settleGesture(s.progress,end,r.velocity,update,done)
        else s.motion=NativeMotion.tweenFloat(s.progress,end,if(s.playerReveal)s.duration.coerceIn(480,700) else if(s.vertical)s.duration.coerceIn(300,600) else if(s.library)s.duration.coerceIn(280,520) else s.duration.coerceIn(300,550),update,done)
    }
    private fun complete(s:Scene,commit:Boolean,notify:Boolean) {
        if(active!==s)return
        active=null
        s.motion?.cancel()
        s.preDraw?.let{if(container.viewTreeObserver.isAlive)container.viewTreeObserver.removeOnPreDrawListener(it)}
        s.source?.alpha=s.sourceAlpha;s.end?.alpha=s.endAlpha;s.heroChrome?.alpha=s.heroChromeAlpha
        (s.source as? CoverCarousel)?.reflectionLayer?.invalidate()
        (s.end as? CoverCarousel)?.reflectionLayer?.invalidate()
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
