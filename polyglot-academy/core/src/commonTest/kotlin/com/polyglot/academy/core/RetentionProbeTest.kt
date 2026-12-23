package com.polyglot.academy.core

import com.polyglot.academy.core.analytics.RetentionBand
import com.polyglot.academy.core.analytics.RetentionCheck
import com.polyglot.academy.core.analytics.RetentionProbe
import com.polyglot.academy.core.model.LanguageCode
import com.polyglot.academy.core.model.ReviewPhase
import com.polyglot.academy.core.model.ReviewState
import com.polyglot.academy.core.util.MILLIS_PER_DAY
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RetentionProbeTest {
    private val now = 1_800_000_000_000L
    private val en = LanguageCode.ENGLISH
    private fun daysAgo(d: Int) = now - d * MILLIS_PER_DAY
    private fun state(id: String, lastDaysAgo: Int, phase: ReviewPhase = ReviewPhase.REVIEW) =
        ReviewState(id, en, phase, intervalDays = 10.0, lastReviewedAtMillis = daysAgo(lastDaysAgo), dueAtMillis = now + MILLIS_PER_DAY)

    @Test
    fun bandsStartAtAWeekAMonthAndThreeMonths() {
        assertEquals(null, RetentionBand.of(6))
        assertEquals(RetentionBand.WEEK, RetentionBand.of(7))
        assertEquals(RetentionBand.WEEK, RetentionBand.of(29))
        assertEquals(RetentionBand.MONTH, RetentionBand.of(30))
        assertEquals(RetentionBand.QUARTER, RetentionBand.of(90))
        assertEquals(RetentionBand.QUARTER, RetentionBand.of(400))
    }

    @Test
    fun onlyOldQuietWordsThatCanBeWrittenAreChosen() {
        val states = listOf(
            state("old", 5), state("recent-review", 1), state("too-young", 4), state("new", 5, ReviewPhase.NEW),
            state("phrase", 5), state("old2", 4),
        )
        val first = mapOf("old" to daysAgo(20), "recent-review" to daysAgo(20), "too-young" to daysAgo(5), "new" to daysAgo(20),
            "phrase" to daysAgo(20), "old2" to daysAgo(40))
        val eligible = setOf("old", "recent-review", "too-young", "new", "old2")
        val picked = RetentionProbe.pick(states, first, eligible, now, { 0.8 }, Random(1))
        assertEquals(setOf("old", "old2"), picked.map { it.state.itemId }.toSet())
        assertEquals(mapOf("old" to 20, "old2" to 40), picked.associate { it.state.itemId to it.ageDays })
        assertTrue(picked.all { it.predicted == 0.8 })
    }

    @Test
    fun aCheckHoldsFiveWordsAndOlderBandsAreNotCrowdedOut() {
        val states = (1..20).map { state("w$it", 5) } + state("q1", 5) + state("m1", 5)
        val first = (1..20).associate { "w$it" to daysAgo(10) } + ("q1" to daysAgo(120)) + ("m1" to daysAgo(45))
        val picked = RetentionProbe.pick(states, first, first.keys, now, { 0.9 }, Random(7))
        assertEquals(RetentionProbe.ITEMS, picked.size)
        assertTrue("q1" in picked.map { it.state.itemId } && "m1" in picked.map { it.state.itemId })
    }

    @Test
    fun summaryComparesWhatWasRememberedWithTheEstimate() {
        val history = listOf(
            RetentionCheck("a", en, daysAgo(14), 10, 0.9, true), RetentionCheck("b", en, daysAgo(14), 12, 0.7, false),
            RetentionCheck("c", en, daysAgo(7), 40, 0.8, true), RetentionCheck("z", LanguageCode.MANDARIN, daysAgo(7), 10, 0.5, true),
        )
        val bands = RetentionProbe.summary(history, en)
        assertEquals(listOf(RetentionBand.WEEK, RetentionBand.MONTH), bands.map { it.band })
        assertEquals(0.5, bands[0].actual)
        assertEquals(0.8, bands[0].predicted, 1e-9)
        assertEquals(1, bands[1].answered)
        assertEquals(daysAgo(7) + 7 * MILLIS_PER_DAY, RetentionProbe.nextCheckAt(history, en))
        assertEquals(0L, RetentionProbe.nextCheckAt(history, LanguageCode.MALAY))
    }

    @Test
    fun onlyTheLatestAnswersAreKeptPerLanguage() {
        val many = (1..RetentionProbe.KEEP + 20).map { RetentionCheck("e$it", en, it.toLong(), 10, 0.9, true) }
        val zh = listOf(RetentionCheck("z", LanguageCode.MANDARIN, 5, 10, 0.9, true))
        val kept = RetentionProbe.append(many, zh)
        assertEquals(RetentionProbe.KEEP, kept.count { it.language == en })
        assertEquals("e21", kept.first { it.language == en }.itemId)
        assertEquals(1, kept.count { it.language == LanguageCode.MANDARIN })
    }
}
