package com.tarjamp.music

import android.util.Log
import androidx.metrics.performance.JankStats
import androidx.metrics.performance.PerformanceMetricsState

/** Optional local telemetry. Constructing it before setContentView must never touch the window. */
class EnginePerf(private val host: MainActivity) {
    private var frames = 0
    private var slow = 0
    private var worstNs = 0L
    @Volatile private var screen = "start"
    @Volatile private var constrained = false
    private var tracker: JankStats? = null
    private var resumed = false
    private var unavailable = false

    // Activity lifecycle and screen changes run on the main thread. Frame callbacks can run off it.
    private fun ensureTracker() {
        if (!resumed || unavailable || tracker != null) return
        val window = host.window
        // peekDecorView does not create a window or mutate the activity before it is ready.
        if (window.peekDecorView() == null) return
        try {
            tracker = JankStats.createAndTrack(window) { frame ->
                synchronized(this) {
                    frames++
                    if (frame.isJank) slow++
                    worstNs = maxOf(worstNs, frame.frameDurationUiNanos)
                    if (frames >= 240) {
                        if (screen == "mix") {
                            if (slow > frames / 5) constrained = true
                            else if (slow < frames / 20) constrained = false
                        }
                        Log.i("TsunaFrame", "screen=$screen frames=$frames jank=$slow worstUiMs=${worstNs / 1_000_000.0}")
                        frames=0; slow=0; worstNs=0
                    }
                }
            }
            publishScreen()
        } catch (e: RuntimeException) {
            disableTelemetry(e)
        } catch (e: LinkageError) {
            disableTelemetry(e)
        }
    }

    private fun disableTelemetry(cause: Throwable) {
        unavailable = true
        try { tracker?.isTrackingEnabled = false } catch (_: RuntimeException) {} catch (_: LinkageError) {}
        tracker = null
        constrained = false
        Log.w("TsunaFrame", "Optional frame telemetry disabled", cause)
    }

    private fun publishScreen() {
        if (tracker == null || unavailable) return
        val decor = host.window.peekDecorView() ?: return
        PerformanceMetricsState.getHolderForHierarchy(decor).state?.putState("screen", screen)
    }

    fun screen(route: String) {
        synchronized(this) {
            if (screen != route) { screen=route; frames=0; slow=0; worstNs=0 }
        }
        if (!resumed || unavailable) return
        ensureTracker()
        try { publishScreen() } catch (e: RuntimeException) { disableTelemetry(e) } catch (e: LinkageError) { disableTelemetry(e) }
    }

    fun portalDelay(playing: Boolean): Long = if (!playing || constrained) 33L else 16L

    fun enabled(on: Boolean) {
        resumed = on
        if (unavailable) return
        if (on) ensureTracker()
        try { tracker?.isTrackingEnabled = on } catch (e: RuntimeException) { disableTelemetry(e) } catch (e: LinkageError) { disableTelemetry(e) }
    }
}
