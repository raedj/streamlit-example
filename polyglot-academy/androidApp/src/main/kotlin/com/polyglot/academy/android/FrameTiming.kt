package com.polyglot.academy.android

import android.app.Activity
import android.util.Log
import androidx.metrics.performance.JankStats
import androidx.metrics.performance.PerformanceMetricsState
import com.polyglot.academy.core.perf.FrameStats

/**
 * MOT-06: debug builds count slow frames with JankStats and log a summary per screen when the app is left
 * (`adb logcat -s PolyglotFrames`). The screen is the top route's name, put in the metrics state by the app.
 * Release builds do not start it.
 */
class FrameTiming private constructor(private val stats: FrameStats, private val jank: JankStats) {
    fun log() {
        stats.summaries().forEach { Log.i(TAG, it.toString() + if (it.withinBudget()) "" else "  (over budget: jank <= 5%, P90 <= 12 ms)") }
        stats.clear()
    }

    companion object {
        private const val TAG = "PolyglotFrames"

        fun start(activity: Activity): FrameTiming {
            val stats = FrameStats()
            val jank = JankStats.createAndTrack(activity.window) { frame ->
                val screen = frame.states.firstOrNull { it.key == "screen" }?.value ?: "app"
                stats.record(screen, frame.frameDurationUiNanos, frame.isJank)
            }
            return FrameTiming(stats, jank)
        }

        /** Names the screen the next frames belong to. */
        fun screen(view: android.view.View, name: String) {
            PerformanceMetricsState.getHolderForHierarchy(view).state?.putState("screen", name)
        }
    }
}
