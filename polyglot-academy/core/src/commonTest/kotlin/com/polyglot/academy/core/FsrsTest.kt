package com.polyglot.academy.core

import com.polyglot.academy.core.model.LanguageCode
import com.polyglot.academy.core.model.RecallRating
import com.polyglot.academy.core.model.ReviewLog
import com.polyglot.academy.core.model.ReviewPhase
import com.polyglot.academy.core.model.ReviewState
import com.polyglot.academy.core.srs.AlgorithmComparer
import com.polyglot.academy.core.srs.AlgorithmComparison
import com.polyglot.academy.core.srs.Fsrs
import com.polyglot.academy.core.srs.ReviewAlgorithm
import com.polyglot.academy.core.srs.SpacedRepetitionScheduler
import com.polyglot.academy.core.util.MILLIS_PER_DAY
import com.polyglot.academy.core.util.MILLIS_PER_MINUTE
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** FSRS-4.5 next to SM-2 (ADVISORY_BOARD REC-006). */
class FsrsTest {
    private val s = SpacedRepetitionScheduler()
    private val t0 = 1_761_300_000_000L
    private fun near(expected: Double, actual: Double, eps: Double = 1e-6) = assertTrue(abs(expected - actual) < eps, "expected $expected, got $actual")

    @Test
    fun theFormulasGiveThePublishedDefaultsAndValues() {
        // Recall is 90% after exactly one stability, so the 90% interval equals the stability.
        near(0.9, Fsrs.retrievability(10.0, 10.0)); near(10.0, Fsrs.intervalDays(10.0))
        assertEquals(listOf(0.4872, 1.4003, 3.7145, 13.8206), RecallRating.entries.map { Fsrs.initialStability(it) })
        near(5.1618, Fsrs.initialDifficulty(RecallRating.GOOD))
        near(5.1618 + 2 * 1.2298, Fsrs.initialDifficulty(RecallRating.AGAIN))
        // Values worked out by hand from the published FSRS-4.5 formulas for D = w4, S = w2, recalled at R = 0.9.
        near(14.094985421, Fsrs.recallStability(5.1618, 3.7145, 0.9, RecallRating.GOOD), 1e-6)
        near(1.418524829, Fsrs.forgetStability(5.1618, 3.7145, 0.9), 1e-6)
        val good = Fsrs.recallStability(5.1618, 3.7145, 0.9, RecallRating.GOOD)
        assertTrue(Fsrs.recallStability(5.1618, 3.7145, 0.9, RecallRating.HARD) < good)
        assertTrue(Fsrs.recallStability(5.1618, 3.7145, 0.9, RecallRating.EASY) > good)
    }

    private fun graduate(algorithm: ReviewAlgorithm): ReviewState {
        val a = s.review(s.newState("w", LanguageCode.ENGLISH, t0), RecallRating.GOOD, t0, algorithm = algorithm).state
        return s.review(a, RecallRating.GOOD, t0 + 10 * MILLIS_PER_MINUTE, algorithm = algorithm).state
    }

    @Test
    fun fsrsSetsTheReviewIntervalsAndSm2KeepsItsOwnWhileBothKeepMemory() {
        val sm2 = graduate(ReviewAlgorithm.SM2)
        val fsrs = graduate(ReviewAlgorithm.FSRS)
        assertEquals(ReviewPhase.REVIEW, fsrs.phase)
        assertEquals(1.0, sm2.intervalDays, "SM-2 graduates to one day")
        assertEquals(4.0, fsrs.intervalDays, "FSRS graduates to its first stability (3.7 days), rounded")
        // Same-day learning steps do not change the memory; both modes keep it.
        assertEquals(Fsrs.initial(RecallRating.GOOD), sm2.memory)
        assertEquals(sm2.memory, fsrs.memory)
        // A lapse keeps FSRS's post-lapse interval for when relearning ends.
        val lapsed = s.review(fsrs, RecallRating.AGAIN, t0 + 4 * MILLIS_PER_DAY, algorithm = ReviewAlgorithm.FSRS).state
        assertEquals(ReviewPhase.RELEARNING, lapsed.phase)
        val back = s.review(lapsed, RecallRating.GOOD, t0 + 4 * MILLIS_PER_DAY + 10 * MILLIS_PER_MINUTE, algorithm = ReviewAlgorithm.FSRS).state
        assertEquals(ReviewPhase.REVIEW, back.phase)
        assertEquals(lapsed.intervalDays, back.intervalDays)
        assertTrue(back.memory!!.stability < fsrs.memory!!.stability)
    }

    @Test
    fun switchingWorksBothWaysAndOldItemsStartFromTheirSm2State() {
        // An item reviewed only under SM-2 before this version: no memory yet.
        val old = ReviewState("w", LanguageCode.ENGLISH, ReviewPhase.REVIEW, ease = 2.5, intervalDays = 10.0, repetitions = 3,
            lastReviewedAtMillis = t0, dueAtMillis = t0 + 10 * MILLIS_PER_DAY)
        val viaFsrs = s.review(old, RecallRating.GOOD, t0 + 10 * MILLIS_PER_DAY, algorithm = ReviewAlgorithm.FSRS).state
        assertNotNull(viaFsrs.memory)
        assertTrue(viaFsrs.intervalDays > 10.0)
        // Back to SM-2: it carries on from the current interval and ease, and the memory is still kept up to date.
        val viaSm2 = s.review(viaFsrs, RecallRating.GOOD, t0 + (10 + viaFsrs.intervalDays.toLong()) * MILLIS_PER_DAY, algorithm = ReviewAlgorithm.SM2).state
        assertEquals(viaFsrs.intervalDays * viaFsrs.ease, viaSm2.intervalDays, 1e-9)
        assertTrue(viaSm2.memory!!.stability > viaFsrs.memory!!.stability)
    }

    @Test
    fun theComparisonScoresBothOnTheLearnersOwnLogAndNeedsEnoughReviews() {
        assertEquals(0, AlgorithmComparer.compare(emptyList()).reviews)
        fun log(item: String, day: Double, r: RecallRating) = ReviewLog(item, t0 + (day * MILLIS_PER_DAY).toLong(), r, 0.0, 0.0, null)
        // Items seen on day 0, then after 1, 3 and 10 days; the later ones forgotten.
        val logs = (1..150).flatMap { i ->
            listOf(log("w$i", 0.0, RecallRating.GOOD), log("w$i", 1.0, RecallRating.GOOD), log("w$i", 4.0, RecallRating.GOOD),
                log("w$i", 14.0, if (i % 2 == 0) RecallRating.AGAIN else RecallRating.GOOD))
        }
        val r = AlgorithmComparer.compare(logs)
        // The first answer predicts nothing, and the next one finds the item still in its learning steps, where SM-2
        // has no interval to predict from; both algorithms are scored on the same remaining reviews.
        assertEquals(300, r.reviews)
        assertFalse(r.enough); assertFalse(r.fsrsBetter, "never suggested before ${AlgorithmComparison.MIN_REVIEWS} reviews")
        assertTrue(r.sm2LogLoss > 0 && r.fsrsLogLoss > 0)
        assertTrue(AlgorithmComparison(500, 0.5, 0.4).fsrsBetter)
        assertFalse(AlgorithmComparison(500, 0.4, 0.5).fsrsBetter)
    }
}
