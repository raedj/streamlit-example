package com.polyglot.academy.core

import com.polyglot.academy.core.perf.FrameStats
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** MOT-06: the numbers the debug build logs per screen, and the budget they are judged by. */
class FrameStatsTest {
    @Test fun theJankShareAndTheNinetiethPercentileArePerScreen() {
        val s = FrameStats()
        repeat(95) { s.record("home", 8_000_000, false) }
        repeat(5) { s.record("home", 40_000_000, true) }
        repeat(10) { s.record("lesson", (it + 1) * 2_000_000L, it == 9) }
        val (home, lesson) = s.summaries()
        assertEquals(FrameStats.Summary("home", 100, 5, 8.0), home)
        assertTrue(home.withinBudget())
        // Ten frames of 2..20 ms: the 9th smallest, 18 ms, is the 90th percentile.
        assertEquals(18.0, lesson.p90Millis)
        assertFalse(lesson.withinBudget())
    }

    @Test fun onlyTheLatestFramesAreKept() {
        val s = FrameStats(keep = 10)
        repeat(10) { s.record("home", 50_000_000, true) }
        repeat(10) { s.record("home", 5_000_000, false) }
        assertEquals(FrameStats.Summary("home", 10, 0, 5.0), s.summaries().single())
    }
}
