package com.tarjamp.music

import android.graphics.Rect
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
        var interactive:Boolean,val sign:Float,val library:Boolean
    ) {
        val frame=NavigationMotion.Frame()
        val cached=ArrayList<View>(2)
        var layerBytes=0L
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
        var stableChrome=false
        var clippedViewport:View?=null
        var previousClip:Rect?=null
        var playerReveal=false
        var expansion:PlayerExpansion?=null
        val hiddenChrome=mutableListOf<Pair<View,Int>>()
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
    // Retain GPU layers only for the lifetime of a gesture. A changing player
    // surface stays live so artwork and its mirror can move independently.
    private fun cache(s:Scene,view:View?){
        val v=view?:return
        if(!v.isHardwareAccelerated||v.layerType!=View.LAYER_TYPE_NONE||v.width<1||v.height<1)return
        val bytes=v.width.toLong()*v.height*4
        if(bytes+s.layerBytes>24L*1024*1024)return
        s.layerBytes+=bytes
        s.cached.add(v)
        v.setLayerType(View.LAYER_TYPE_HARDWARE,null)
    }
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
        s.playerReveal=s.vertical && (s.art?.destination==1 || s.art?.destination==3 ||
            (s.interactive && (host.gestureKind==2 || host.gestureKind==3)))
        if(s.playerReveal){
            val base=if(s.back)s.current else s.old
            val baseBody=if(s.back)s.incoming else s.outgoing
            val source=(dock(base,baseBody) as? ViewGroup)?.getChildAt(0)
            s.expansion=PlayerExpansion(if(s.back)s.old else s.current,
                if(s.back)s.outgoing else s.incoming,source,container,
                (if(s.back)s.art?.source else s.target) as? CoverCarousel,
                if(s.back)s.target else s.art?.source)
            Log.i("TarjaMotion","playerExpansion live="+s.expansion?.live+" back="+s.back)
            s.current.alpha=1f
            s.old.alpha=1f
        }
        else if(s.art?.destination!=2&&s.art?.destination!=5&&dock(s.old,s.outgoing)!=null&&dock(s.current,s.incoming)!=null)stableChrome(s)
        val art=s.art
        val target=s.target
        val bitmap=art?.bitmap
        if(s.expansion?.live!=true&&s.mode==0&&art!=null&&art.source !is MainActivity.HeroImage&&target !is MainActivity.HeroImage&&bitmap!=null&&!bitmap.isRecycled&&target!=null&&target.width>1&&target.height>1){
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
        if(s.interactive&&s.back&&!s.vertical&&s.mode==0)s.old.bringToFront()
        else if(s.art?.destination==2||s.art?.destination==5)s.current.bringToFront()
        else if(s.vertical&&!s.back)s.current.bringToFront()
        else if(s.vertical)s.old.bringToFront()
        else if(s.stableChrome || s.back || s.mode==1 || !s.interactive)s.old.bringToFront() else s.current.bringToFront()
        if(s.playerReveal){
            // The stationary page already has a display list. A new full-screen
            // texture here costs an upload at the start of every drag.
            if(s.expansion?.live!=true)cache(s,if(s.back)s.outgoing else s.incoming)
        }else if(s.stableChrome){
            cache(s,s.outgoing)
            cache(s,s.incoming)
        }else{
            cache(s,s.old)
            cache(s,s.current)
        }
        metrics.begin()
        apply(s,s.progress)
        if(!s.interactive) settle(s,Release(true,0f)) else s.release?.let{settle(s,it)}
    }
    fun resume():Float {
        val s=active?:return -1f
        if(!s.interactive){
            if(!s.ready||!s.playerReveal||host.gestureOrigin==null)return -1f
            s.interactive=true
            host.gestureKind=if(s.back)3 else 2
            host.gestureSign=if(s.back)1f else -1f
        }else if(s.release==null)return -1f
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
    private fun contentOffset(s:Scene):Float{
        return (if(s.back)s.outgoing else s.incoming)?.translationY?:0f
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
            s.expansion?.update(expanded)
            s.morph?.let{
                it.progress=p
                it.invalidateSelf()
                val cover=if(s.back)s.source else s.end
                (cover as? CoverCarousel)?.reflectionLayer?.let{layer->
                    layer.translationY=contentOffset(s)
                    layer.alpha=smooth((expanded-.22f)/.78f)
                }
            }
            return
        }
        // A back swipe is a spatial transition, not just an opacity change.
        // The retiring page tracks the finger; the destination follows at depth.
        if(s.interactive&&s.back&&!s.vertical&&s.mode==0&&s.morph==null){
            val sign=if(s.sign<0f)-1f else 1f
            val width=container.width.toFloat()
            val progress=s.progress
            old.translationX=sign*width*progress
            current.translationX=-sign*width*.24f*(1f-progress)
            old.alpha=1f;current.alpha=1f
            return
        }
        val artist=s.art?.destination==2||s.art?.destination==5
        if(artist){
            val p=s.progress
            val opening=s.art?.destination==2
            val expanded=if(opening)p else 1f-p
            // Only the artist portrait moves. Keep both surfaces at their layout size.
            // The incoming page is on top, so its alpha alone gives a true crossfade.
            NativeMotion.dissolve(old,current,p,s.back,.12f)
            s.morph?.let{
                val handoff=smooth((expanded-.58f)/.42f)
                it.progress=if(opening)1f-(1f-p)*(1f-p) else p*p
                if(opening)s.end?.alpha=s.endAlpha*handoff
                else s.source?.alpha=s.sourceAlpha*handoff
                it.setAlpha(((1f-handoff)*255).toInt())
                s.heroChrome?.alpha=s.heroChromeAlpha*smooth((expanded-.38f)/.62f)
            }
            return
        }
        NativeMotion.dissolve(old,current,s.progress,s.back,if(s.mode==1)0f else if(s.stableChrome).09f else .12f)
        s.morph?.let{it.progress=s.progress;it.invalidateSelf()}
    }

    private fun settle(s:Scene,r:Release) {
        if(active!==s)return
        s.motion?.cancel()
        val end=if(r.commit)1f else 0f
        val update=Consumer<Float>{if(active===s)apply(s,it)}
        val done=Runnable{if(active===s)complete(s,r.commit,true)}
        if(s.interactive){
            s.motion=NativeMotion.settleGesture(s.progress,end,r.velocity,update,done)
        }
        else if(s.art?.destination==2||s.art?.destination==5)
            s.motion=NativeMotion.linearFloat(s.progress,end,s.duration.coerceIn(390,540),update,done)
        else s.motion=NativeMotion.tweenFloat(s.progress,end,if(s.playerReveal)s.duration.coerceIn(360,550) else if(s.vertical)s.duration.coerceIn(255,450) else if(s.library)s.duration.coerceIn(280,520) else s.duration.coerceIn(230,390),update,done)
    }
    private fun complete(s:Scene,commit:Boolean,notify:Boolean) {
        if(active!==s)return
        active=null
        s.motion?.cancel()
        s.preDraw?.let{if(container.viewTreeObserver.isAlive)container.viewTreeObserver.removeOnPreDrawListener(it)}
        s.cached.forEach{it.setLayerType(View.LAYER_TYPE_NONE,null)}
        s.cached.clear()
        s.expansion?.clear()
        s.source?.alpha=s.sourceAlpha;s.end?.alpha=s.endAlpha;s.heroChrome?.alpha=s.heroChromeAlpha
        for(view in arrayOf(s.source,s.end)){
            (view as? CoverCarousel)?.reflectionLayer?.let{it.translationY=0f;it.alpha=1f;it.invalidate()}
        }
        s.morph?.let{container.overlay.remove(it)}
        reset(s.incoming);reset(s.outgoing);reset(s.old);reset(s.current)
        s.clippedViewport?.clipBounds=s.previousClip
        if(s.stableChrome) {
            s.old.background=s.oldBackground
            s.hiddenChrome.forEach{(view,visibility)->view.visibility=visibility}
        }
        retain(if(commit)s.current else s.old)
        metrics.finish()
        if(notify&&!host.destroyed){
            host.motionFinished(!commit)
            host.mixBackdrop?.postInvalidateOnAnimation()
            host.waveOrb?.postInvalidateOnAnimation()
        }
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

