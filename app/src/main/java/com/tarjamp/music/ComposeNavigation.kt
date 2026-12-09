package com.tarjamp.music

import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.FrameMetrics
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlin.math.max
import kotlin.math.pow

/** Two live pages, one gesture progress. No page snapshot or rectangular page reveal. */
class ComposeNavigation(private val host: MainActivity, private val container: FrameLayout) {
    private data class Release(val commit: Boolean, val velocity: Float)
    private class Scene(
        val id: Int, val current: FrameLayout, val outgoing: FrameLayout?,
        val back: Boolean, val vertical: Boolean, val mode: Int, val duration: Int,
        val art: MainActivity.ArtMorph?, val target: View?, val interactive: Boolean, val sign: Float,
        val focus: RectF? = null
    ) {
        var laidOut = false
        var incomingBody: View? = null
        var outgoingBody: View? = null
        val progress = mutableFloatStateOf(if (outgoing == null) 1f else 0f)
        val release = mutableStateOf<Release?>(null)
    }
    private var scene by mutableStateOf<Scene?>(null)
    private var serial = 0
    private val metrics = FrameProbe(host)
    private val compose = ComposeView(host).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        setContent { scene?.let { Render(it) } }
    }
    init { container.addView(compose, FrameLayout.LayoutParams(-1, -1)) }

    fun present(current: FrameLayout, outgoing: FrameLayout?, back: Boolean, vertical: Boolean,
                mode: Int, duration: Int, art: MainActivity.ArtMorph?, target: View?,
                interactive: Boolean, sign: Float) {
        val usable = outgoing?.takeIf { it !== current && it.isAttachedToWindow }
        val picture = art?.takeIf { usable != null && target != null && mode == 0 && it.destination != 2 }
        serial++
        scene = Scene(serial, current, usable, back, vertical, mode, duration,
            picture, if (picture == null) null else target, interactive && usable != null, sign,
            art?.takeIf { it.destination == 2 }?.from)
        host.screenAnimating = usable != null
        if (usable == null) metrics.finish()
    }

    /** MotionEvent updates exactly the same state read by the Compose render layers. */
    fun drag(fraction: Float) {
        val s = scene ?: return
        if (s.interactive && s.release.value == null) setProgress(s, fraction)
    }
    fun release(commit: Boolean, velocity: Float) {
        val s = scene ?: return
        if (s.interactive && s.release.value == null) {
            Log.i("TarjaMotion","gestureRelease fraction="+s.progress.floatValue+" commit="+commit+" velocity="+velocity)
            s.release.value = Release(commit, velocity.coerceIn(-4f,4f))
        }
    }

    private fun reset(v: View) {
        v.translationX=0f;v.translationY=0f;v.scaleX=1f;v.scaleY=1f;v.alpha=1f
        v.pivotX=v.width*.5f;v.pivotY=v.height*.5f
    }

    // Only the weighted content column moves. The window, background and dock
    // retain their bounds throughout navigation, including interactive back.
    private fun findBody(page: FrameLayout): View? {
        for (i in 0 until page.childCount) {
            val root = page.getChildAt(i) as? LinearLayout ?: continue
            for (j in 0 until root.childCount) {
                val child = root.getChildAt(j)
                val lp = child.layoutParams as? LinearLayout.LayoutParams
                if (lp != null && lp.weight > 0f) return child
            }
        }
        return null
    }
    private fun anchor(v: View?, focus: RectF?) {
        if (v == null) return
        if (focus == null) {
            v.pivotX = v.width * .5f
            v.pivotY = v.height * .45f
            return
        }
        val hostLocation = IntArray(2)
        val viewLocation = IntArray(2)
        container.getLocationOnScreen(hostLocation)
        v.getLocationOnScreen(viewLocation)
        v.pivotX = (focus.centerX()+hostLocation[0]-viewLocation[0]).coerceIn(0f,v.width.toFloat())
        v.pivotY = (focus.centerY()+hostLocation[1]-viewLocation[1]).coerceIn(0f,v.height.toFloat())
    }
    private fun smooth(value: Float): Float {
        val x = value.coerceIn(0f,1f)
        return x*x*(3f-2f*x)
    }
    private fun setProgress(s: Scene, value: Float) {
        val p = value.coerceIn(0f,1f)
        if (s.laidOut && s.mode == 0) {
            val direction = if (s.back) (if (s.sign != 0f) s.sign else 1f) else
                (if (s.sign != 0f) -s.sign else 1f)
            val density = host.resources.displayMetrics.density
            val span = if (s.vertical) s.current.height.toFloat() else s.current.width.toFloat()
            val primary = if (s.interactive) span * (if (s.vertical) .34f else .42f)
                else (if (s.vertical) 76f else 42f) * density
            val secondary = (if (s.vertical) 24f else 18f) * density
            fun position(v: View?, offset: Float, scale: Float) {
                if (v == null) return
                v.translationX = if (s.vertical) 0f else offset
                v.translationY = if (s.vertical) offset else 0f
                v.scaleX = scale
                v.scaleY = scale
            }
            if (s.vertical) {
                // Preserve the artwork-led player / lyrics transition.
                if (s.back) {
                    position(s.outgoingBody, direction * primary * p, 1f)
                    position(s.incomingBody, -direction * secondary * (1f-p), 1f)
                } else {
                    position(s.outgoingBody, -direction * secondary * p, 1f)
                    position(s.incomingBody, direction * primary * (1f-p), 1f)
                }
            } else if (s.back) {
                // Reverse the folder zoom toward the original selected row.
                val shift = if (s.interactive) direction * primary * p else direction * 14f * density * p
                position(s.outgoingBody, shift, 1f-.12f*p)
                position(s.incomingBody, -direction * 12f * density * (1f-p), 1f+.24f*(1f-p))
                s.outgoingBody?.alpha=1f-smooth((p-.38f)/.58f)
            } else {
                // The selected item is the visual origin; no whole-window zoom.
                position(s.outgoingBody, -direction * 12f * density * p, 1f+.24f*p)
                position(s.incomingBody, direction * 20f * density * (1f-p), .88f+.12f*p)
                s.outgoingBody?.alpha=1f-smooth((p-.38f)/.58f)
            }
        }
        s.progress.floatValue = p
    }

    @Composable private fun Render(s: Scene) {
        var ready by remember(s.id) { mutableStateOf(s.outgoing == null) }
        var overlay by remember(s.id) { mutableStateOf<MainActivity.MorphArt?>(null) }
        val old = s.outgoing
        LaunchedEffect(s.id) {
            if (old == null) return@LaunchedEffect
            var sourceAlpha = 1f
            var targetAlpha = 1f
            var source: View? = null
            var target: View? = null
            var cancelled = false
            try {
                // Both pages must have their final layout before calculating artwork bounds.
                for (i in 0 until 6) {
                    if (s.current.isAttachedToWindow && s.current.isLaidOut &&
                        (s.target == null || s.target.isLaidOut)) break
                    withFrameNanos { }
                }
                val data = s.art
                val endView = s.target
                if (data != null && endView != null && endView.isShown && endView.width > 1 && endView.height > 1) {
                    val end = host.screenRect(endView)
                    if (end.width() > 1 && end.height() > 1) {
                        val radius = host.dp((if (data.destination == 2) 0 else if (data.destination == 3) host.dockRadius / 2 else host.radius).toFloat()).toFloat()
                        overlay = MainActivity.MorphArt(data.bitmap, data.from, end, data.radius, radius)
                        source = data.source
                        sourceAlpha = source.alpha
                        source.alpha = 0f
                        target = endView
                        targetAlpha = target.alpha
                        target.alpha = 0f
                    }
                }
                reset(old)
                s.incomingBody = findBody(s.current)
                s.outgoingBody = findBody(old)
                if (!s.vertical) {
                    anchor(s.outgoingBody, if (s.back) null else s.focus)
                    anchor(s.incomingBody, if (s.back) s.focus else null)
                }
                s.laidOut = true
                setProgress(s, s.progress.floatValue)
                metrics.begin()
                ready = true
                val release = if (s.interactive) snapshotFlow { s.release.value }.filterNotNull().first() else Release(true,0f)
                cancelled = !release.commit
                val start = s.progress.floatValue
                val animation = Animatable(start)
                val duration = if (s.vertical) s.duration.coerceIn(220,380)
                    else (s.duration * .72f).toInt().coerceIn(170,300)
                val speed = 240f / duration
                val spec: AnimationSpec<Float> = if (s.interactive)
                    spring(dampingRatio=.97f, stiffness=680f*speed.pow(2), visibilityThreshold=.003f)
                else tween(duration, easing=CubicBezierEasing(.2f,.0f,.12f,1f))
                animation.animateTo(if (release.commit) 1f else 0f, spec, initialVelocity=release.velocity) {
                    setProgress(s, value)
                }
            } finally {
                source?.alpha=sourceAlpha
                target?.alpha=targetAlpha
                overlay=null
                s.laidOut = false
                s.outgoingBody?.let { reset(it) }
                s.incomingBody?.let { reset(it) }
                reset(old)
                metrics.finish()
                if (scene?.id==s.id&&!host.destroyed) {
                    val visible=if(cancelled) old else s.current
                    scene=Scene(++serial,visible,null,false,false,0,0,null,null,false,0f)
                    host.motionFinished(cancelled)
                }
            }
        }
        Box(Modifier.fillMaxSize()) {
            val pages=if(old==null) listOf(s.current) else listOf(old,s.current)
            for(page in pages) key(page) {
                val outgoing=page===old
                val oldOnTop=s.back||s.mode==1||!ready
                AndroidView(factory={
                    (page.parent as? ViewGroup)?.removeView(page)
                    page
                }, modifier=Modifier.fillMaxSize().zIndex(if(outgoing==oldOnTop)1f else 0f)
                    .graphicsLayer {
                        val p=s.progress.floatValue.coerceIn(0f,1f)
                        clip=true
                        alpha=1f;scaleX=1f;scaleY=1f;translationX=0f;translationY=0f
                        transformOrigin=TransformOrigin(.5f,.5f)
                        if(old!=null) {
                            if(!ready) alpha=if(outgoing)1f else 0f
                            // Crossfade full-size, stationary surfaces; never expose
                            // the container as a detached, shrinking page.
                            else {
                                val blend = if (s.vertical || s.mode == 1) p else smooth((p-.18f)/.64f)
                                if(oldOnTop) alpha=if(outgoing)1f-blend else 1f
                                else alpha=if(outgoing)1f else blend
                            }
                        }
                    })
            }
            overlay?.let { art ->
                Canvas(Modifier.fillMaxSize().zIndex(3f)) {
                    art.progress=s.progress.floatValue.coerceIn(0f,1f)
                    art.setBounds(0,0,size.width.toInt(),size.height.toInt())
                    drawIntoCanvas { art.draw(it.nativeCanvas) }
                }
            }
        }
    }

    fun dispose() {
        metrics.close()
        compose.disposeComposition()
    }

    /** Local frame timing for real-device logcat profiling, not a claim of 120 fps. */
    private class FrameProbe(private val h: MainActivity) {
        private var active = false
        private var frames = 0
        private var slow = 0
        private var maxNs = 0L
        private var lost = 0
        private val listener = Window.OnFrameMetricsAvailableListener { _, data, dropped ->
            if (active) {
                val ns = data.getMetric(FrameMetrics.TOTAL_DURATION)
                if (ns > 0) {
                    frames++; maxNs = max(maxNs, ns)
                    if (ns > budgetNs) slow++
                }
                lost += dropped
            }
        }
        private val budgetNs: Long
            get() = (1_000_000_000.0 / h.windowManager.defaultDisplay.refreshRate.coerceAtLeast(30f)).toLong()
        init { h.window.addOnFrameMetricsAvailableListener(listener, Handler(Looper.getMainLooper())) }
        fun begin() { frames=0;slow=0;maxNs=0;lost=0;active=true }
        fun finish() {
            if (!active) return
            active=false
            Log.i("TarjaMotion","frames=$frames overBudget=$slow maxMs="+maxNs/1e6+" droppedMetrics=$lost")
        }
        fun close() { finish(); h.window.removeOnFrameMetricsAvailableListener(listener) }
    }
}
