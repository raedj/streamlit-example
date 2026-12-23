package com.polyglot.academy.core.srs

import com.polyglot.academy.core.model.RecallRating
import com.polyglot.academy.core.model.ReviewLog
import com.polyglot.academy.core.util.MILLIS_PER_DAY
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToLong

/** Which algorithm sets the review intervals (ADVISORY_BOARD REC-006). Both keep their state, so switching is safe either way. */
@kotlinx.serialization.Serializable
enum class ReviewAlgorithm { SM2, FSRS }

/** FSRS memory state of one item: stability in days (recall is 90% after that long) and difficulty 1..10. */
data class Memory(val stability: Double, val difficulty: Double)

/**
 * FSRS-4.5 (Free Spaced Repetition Scheduler, Jarrett Ye and contributors), written for this app from the formulas and
 * default parameters published on the open-spaced-repetition wiki ("The Algorithm"). No code was copied.
 * The parameters are the published defaults; they are not fitted to this learner (no optimiser here).
 * Same-day steps (learning and relearning minutes) do not change the memory state, as in FSRS-4.5's training data.
 */
object Fsrs {
    /** FSRS-4.5 default parameters w0..w16. */
    val DEFAULT_W = doubleArrayOf(
        0.4872, 1.4003, 3.7145, 13.8206, 5.1618, 1.2298, 0.8975, 0.031, 1.6474,
        0.1367, 1.0461, 2.1072, 0.0793, 0.3246, 1.587, 0.2272, 2.8755,
    )
    const val DECAY = -0.5
    const val FACTOR = 19.0 / 81.0
    const val MIN_STABILITY = 0.1

    private val w = DEFAULT_W
    private fun g(r: RecallRating) = when (r) { RecallRating.AGAIN -> 1; RecallRating.HARD -> 2; RecallRating.GOOD -> 3; RecallRating.EASY -> 4 }

    /** Probability of recall [elapsedDays] after the last review. */
    fun retrievability(elapsedDays: Double, stability: Double): Double = (1 + FACTOR * max(0.0, elapsedDays) / stability).pow(DECAY)

    /** Days until recall drops to [retention]; equals the stability at 0.9. */
    fun intervalDays(stability: Double, retention: Double = 0.9): Double = stability / FACTOR * (retention.pow(1 / DECAY) - 1)

    fun initialStability(r: RecallRating) = max(MIN_STABILITY, w[g(r) - 1])
    fun initialDifficulty(r: RecallRating) = (w[4] - (g(r) - 3) * w[5]).coerceIn(1.0, 10.0)
    fun initial(r: RecallRating) = Memory(initialStability(r), initialDifficulty(r))

    fun nextDifficulty(d: Double, r: RecallRating): Double {
        val next = d - w[6] * (g(r) - 3)
        return (w[7] * initialDifficulty(RecallRating.GOOD) + (1 - w[7]) * next).coerceIn(1.0, 10.0)
    }

    fun recallStability(d: Double, s: Double, rr: Double, r: RecallRating): Double {
        val hard = if (r == RecallRating.HARD) w[15] else 1.0
        val easy = if (r == RecallRating.EASY) w[16] else 1.0
        return s * (exp(w[8]) * (11 - d) * s.pow(-w[9]) * (exp(w[10] * (1 - rr)) - 1) * hard * easy + 1)
    }

    fun forgetStability(d: Double, s: Double, rr: Double): Double =
        min(s, w[11] * d.pow(-w[12]) * ((s + 1).pow(w[13]) - 1) * exp(w[14] * (1 - rr)))

    /** The memory after a review [elapsedDays] since the last one. */
    fun next(m: Memory, r: RecallRating, elapsedDays: Double): Memory {
        val rr = retrievability(elapsedDays, m.stability)
        val s = if (r == RecallRating.AGAIN) forgetStability(m.difficulty, m.stability, rr) else recallStability(m.difficulty, m.stability, rr, r)
        return Memory(max(MIN_STABILITY, s), nextDifficulty(m.difficulty, r))
    }

    /**
     * A starting memory for an item reviewed only under SM-2 so far. SM-2 schedules an item so recall is about 90%
     * when it is due, which is what FSRS stability means, so the current interval is taken as the stability; the
     * ease (1.3..3.0) is mapped onto difficulty (10..1). This is an approximation, used once per item.
     */
    fun fromSm2(intervalDays: Double, ease: Double): Memory =
        Memory(max(MIN_STABILITY, intervalDays), (10 - (ease - 1.3) / (3.0 - 1.3) * 9).coerceIn(1.0, 10.0))
}

/** How well each algorithm predicted the learner's own answers (REC-006): log loss, lower is better. */
data class AlgorithmComparison(val reviews: Int, val sm2LogLoss: Double, val fsrsLogLoss: Double) {
    val enough: Boolean get() = reviews >= MIN_REVIEWS
    /** FSRS is suggested only with enough reviews and a lower error on them. */
    val fsrsBetter: Boolean get() = enough && fsrsLogLoss < sm2LogLoss
    companion object { const val MIN_REVIEWS = 500 }
}

/**
 * Replays a learner's saved review log through both algorithms and, before each review at least a day after the
 * previous one, asks each how likely recall was; the answer (anything but "again" counts as recalled) scores them.
 */
object AlgorithmComparer {
    fun compare(logs: List<ReviewLog>, scheduler: SpacedRepetitionScheduler = SpacedRepetitionScheduler()): AlgorithmComparison {
        var n = 0; var sm2 = 0.0; var fsrs = 0.0
        logs.groupBy { it.itemId }.forEach { (id, list) ->
            var state = scheduler.newState(id, com.polyglot.academy.core.model.LanguageCode.ENGLISH, list.first().reviewedAtMillis)
            for (log in list.sortedBy { it.reviewedAtMillis }) {
                val last = state.lastReviewedAtMillis
                val m = state.memory
                if (last != null && m != null && log.reviewedAtMillis - last >= MILLIS_PER_DAY && state.intervalDays > 0) {
                    val recalled = log.rating != RecallRating.AGAIN
                    val elapsed = (log.reviewedAtMillis - last).toDouble() / MILLIS_PER_DAY
                    sm2 += loss(scheduler.estimatedRetention(state, log.reviewedAtMillis), recalled)
                    fsrs += loss(Fsrs.retrievability(elapsed, m.stability), recalled)
                    n++
                }
                state = scheduler.review(state, log.rating, log.reviewedAtMillis, algorithm = ReviewAlgorithm.SM2).state
            }
        }
        return if (n == 0) AlgorithmComparison(0, 0.0, 0.0) else AlgorithmComparison(n, sm2 / n, fsrs / n)
    }

    private fun loss(p: Double, recalled: Boolean): Double {
        val q = p.coerceIn(1e-4, 1 - 1e-4)
        return -(if (recalled) ln(q) else ln(1 - q))
    }
}

internal fun daysToMillis(days: Double): Long = (days * MILLIS_PER_DAY).roundToLong()
