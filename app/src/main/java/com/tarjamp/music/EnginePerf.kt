package com.tarjamp.music

import android.util.Log
import androidx.metrics.performance.JankStats
import androidx.metrics.performance.PerformanceMetricsState

/** Local aggregate only: zero network, no media/artist identifiers, no per-frame logging. */
class EnginePerf(private val host: MainActivity) {
    private var frames = 0
    private var slow = 0
    private var worstNs = 0L
    @Volatile private var screen = "start"
    @Volatile private var constrained = false
    private val tracker = JankStats.createAndTrack(host.window) { frame ->
        synchronized(this) {
            frames++
            if (frame.isJank) slow++
            worstNs = maxOf(worstNs, frame.frameDurationUiNanos)
            if (frames >= 240) {
                if (screen == "mix") { if (slow > frames / 5) constrained = true else if (slow < frames / 20) constrained = false }
                Log.i("TsunaFrame", "screen=$screen frames=$frames jank=$slow worstUiMs=${worstNs / 1_000_000.0}")
                frames=0; slow=0; worstNs=0
            }
        }
    }
    fun screen(route: String) {
        synchronized(this) {
            if (screen != route) { screen=route; frames=0; slow=0; worstNs=0 }
        }
        PerformanceMetricsState.getHolderForHierarchy(host.window.decorView).state?.putState("screen", route)
    }
    fun portalDelay(playing: Boolean): Long = if (!playing || constrained) 33L else 16L
    fun enabled(on: Boolean) { tracker.isTrackingEnabled = on }
}
