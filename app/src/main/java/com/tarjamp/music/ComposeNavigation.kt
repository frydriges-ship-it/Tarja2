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
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce
import androidx.dynamicanimation.animation.DynamicAnimation
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.pow

/**
 * First migration slice: Compose owns presentation of the classic Java screens.
 * Existing widgets and playback service remain unchanged. Two live views are kept
 * during transitions; one Animatable controls both pages and artwork.
 */
class ComposeNavigation(private val host: MainActivity, private val container: FrameLayout) {
    private data class Scene(
        val id: Int, val current: FrameLayout, val outgoing: FrameLayout?,
        val back: Boolean, val vertical: Boolean, val mode: Int, val duration: Int,
        val art: MainActivity.ArtMorph?, val target: View?,
        val startX: Float, val startY: Float, val velocity: Float
    )
    private var scene by mutableStateOf<Scene?>(null)
    private var serial = 0
    private val metrics = FrameProbe(host)
    private val compose = ComposeView(host).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        setContent { scene?.let { Render(it) } }
    }
    private var dragX: SpringAnimation? = null
    private var dragY: SpringAnimation? = null

    init { container.addView(compose, FrameLayout.LayoutParams(-1, -1)) }

    fun present(current: FrameLayout, outgoing: FrameLayout?, back: Boolean, vertical: Boolean,
                mode: Int, duration: Int, art: MainActivity.ArtMorph?, target: View?,
                vx: Float, vy: Float) {
        dragX?.cancel(); dragY?.cancel()
        dragX = null; dragY = null
        val x = outgoing?.translationX ?: 0f
        val y = outgoing?.translationY ?: 0f
        val span = max(1, if (vertical) container.height else container.width).toFloat()
        val remaining = max(.08f, 1f - abs(if (vertical) y else x) / span)
        val velocity = if (back) abs(if (vertical) vy else vx) / (span * remaining) else 0f
        val usable = outgoing?.takeIf { it !== current && it.isAttachedToWindow }
        val picture = art?.takeIf { usable != null && target != null && mode == 0 && (abs(x)+abs(y))<2f }
        serial++
        scene = Scene(serial, current, usable, back, vertical, mode, duration,
            picture, target, x, y, velocity.coerceIn(0f, 5f))
        host.screenAnimating = usable != null
        if (usable == null) metrics.finish()
    }

    fun cancelDrag(view: View?, vx: Float, vy: Float) {
        if (view == null) return
        dragX?.cancel(); dragY?.cancel()
        fun springAxis(property: DynamicAnimation.ViewProperty, velocity: Float): SpringAnimation =
            SpringAnimation(view, property, 0f).apply {
                spring = SpringForce(0f).setStiffness(550f).setDampingRatio(.88f)
                setStartVelocity(velocity.coerceIn(-5000f, 5000f))
                start()
            }
        dragX = springAxis(DynamicAnimation.TRANSLATION_X, vx)
        dragY = springAxis(DynamicAnimation.TRANSLATION_Y, vy)
    }

    private fun reset(v: View) {
        v.translationX = 0f; v.translationY = 0f
        v.scaleX = 1f; v.scaleY = 1f; v.alpha = 1f
    }

    @Composable private fun Render(s: Scene) {
        val progress = remember(s.id) { Animatable(if (s.outgoing == null) 1f else 0f) }
        var ready by remember(s.id) { mutableStateOf(s.outgoing == null) }
        var overlay by remember(s.id) { mutableStateOf<MainActivity.MorphArt?>(null) }
        var bounds by remember(s.id) { mutableStateOf<RectF?>(null) }
        val old = s.outgoing
        // The new page is already measured before the spring starts. No screenshots of pages.
        LaunchedEffect(s.id) {
            if (old == null) return@LaunchedEffect
            var sourceAlpha = 1f
            var targetAlpha = 1f
            var source: View? = null
            var target: View? = null
            try {
                repeat(12) {
                    if (!s.current.isAttachedToWindow || !s.current.isLaidOut ||
                        (s.target != null && !s.target.isLaidOut)) withFrameNanos { }
                }
                val data = s.art
                val endView = s.target
                if (data != null && endView != null && endView.isShown && endView.width > 1 && endView.height > 1) {
                    val end = host.screenRect(endView)
                    if (end.width() > 1 && end.height() > 1) {
                        bounds = if (s.back) end else data.from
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
                ready = true
                metrics.begin()
                val speed = 300f / s.duration.coerceIn(150, 750)
                val spec: AnimationSpec<Float> = if (s.mode == 1) tween(s.duration, easing = FastOutSlowInEasing)
                    else spring(dampingRatio = .95f, stiffness = 800f * speed.pow(2), visibilityThreshold = .0015f)
                progress.animateTo(1f, spec, initialVelocity = s.velocity) {
                    val p = value.coerceIn(0f, 1f)
                    target?.alpha = targetAlpha * ((p - .68f) / .32f).coerceIn(0f, 1f)
                }
            } finally {
                source?.alpha = sourceAlpha
                target?.alpha = targetAlpha
                overlay = null
                bounds = null
                reset(old)
                metrics.finish()
                if (scene?.id == s.id && !host.destroyed) {
                    host.screenAnimating = false
                    scene = s.copy(outgoing = null, art = null, target = null)
                }
            }
        }
        Box(Modifier.fillMaxSize()) {
            val pages = if (old == null) listOf(s.current) else listOf(old, s.current)
            for (page in pages) key(page) {
                val outgoing = page === old
                val shared = bounds
                val oldOnTop = s.back || s.mode == 1 || !ready
                AndroidView(
                    factory = {
                        (page.parent as? ViewGroup)?.removeView(page)
                        page
                    },
                    modifier = Modifier.fillMaxSize().zIndex(if (outgoing == oldOnTop) 1f else 0f)
                        .graphicsLayer {
                            val p = progress.value.coerceIn(0f, 1f)
                            clip = true
                            alpha = 1f
                            scaleX = 1f; scaleY = 1f
                            translationX = 0f; translationY = 0f
                            shape = androidx.compose.ui.graphics.RectangleShape
                            if (old != null) {
                                if (!ready) {
                                    alpha = if (outgoing) 1f else 0f
                                } else if (shared != null) {
                                    // Clip an opaque page to its expanding artwork bounds; no text crossfade.
                                    val topPage = if (s.back) outgoing else !outgoing
                                    if (topPage) {
                                        val t = if (s.back) 1f - p else p
                                        val w = size.width; val h = size.height
                                        val l = shared.left.coerceIn(0f, w) * (1f - t)
                                        val top = shared.top.coerceIn(0f, h) * (1f - t)
                                        val r = shared.right.coerceIn(0f, w) * (1f - t) + w * t
                                        val b = shared.bottom.coerceIn(0f, h) * (1f - t) + h * t
                                        shape = GenericShape { _, _ -> addRect(Rect(l, top, max(l+1f,r), max(top+1f,b))) }
                                    }
                                } else if (s.mode == 1) {
                                    alpha = if (outgoing) 1f-p else 1f
                                } else {
                                    val dx = if (s.vertical) 0f else size.width
                                    val dy = if (s.vertical) size.height else 0f
                                    if (s.back) {
                                        val endX = if (s.vertical) 0f else if (s.startX < 0f) -dx else dx
                                        if (outgoing) {
                                            translationX = s.startX + (endX-s.startX)*p
                                            translationY = s.startY + (dy-s.startY)*p
                                        } else {
                                            translationX = -dx*.13f*(1f-p)
                                            translationY = -dy*.12f*(1f-p)
                                            scaleX = .975f+.025f*p; scaleY = scaleX
                                        }
                                    } else if (outgoing) {
                                        translationX = -dx*.15f*p; translationY = -dy*.10f*p
                                    } else {
                                        translationX = dx*(1f-p); translationY = dy*(1f-p)
                                    }
                                }
                            }
                        }
                )
            }
            overlay?.let { art ->
                Canvas(Modifier.fillMaxSize().zIndex(3f)) {
                    art.progress = progress.value.coerceIn(0f, 1f)
                    art.setBounds(0, 0, size.width.toInt(), size.height.toInt())
                    drawIntoCanvas { art.draw(it.nativeCanvas) }
                }
            }
        }
    }

    fun dispose() {
        dragX?.cancel(); dragY?.cancel()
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
