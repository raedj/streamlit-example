package com.polyglot.academy.core.analytics

import com.polyglot.academy.core.model.LanguageCode
import com.polyglot.academy.core.model.ReviewPhase
import com.polyglot.academy.core.model.ReviewState
import com.polyglot.academy.core.util.MILLIS_PER_DAY
import kotlinx.serialization.Serializable
import kotlin.random.Random

/**
 * One answer in a retention check: a word learned some time ago and not reviewed for a few days, recalled
 * by writing it from its meaning (ADVISORY_BOARD REC-004). [predicted] is what the schedule expected at that
 * moment, so the app can show how far its estimate is from what the learner actually remembered.
 */
@Serializable
data class RetentionCheck(
    val itemId: String,
    val language: LanguageCode,
    val atMillis: Long,
    /** Days since the word was first reviewed. */
    val ageDays: Int,
    val predicted: Double,
    val correct: Boolean,
)

/** How long ago a word was first learned. Words learned less than a week ago are not checked. */
enum class RetentionBand(val fromDays: Int) {
    WEEK(7), MONTH(30), QUARTER(90);

    companion object {
        fun of(ageDays: Int): RetentionBand? = entries.lastOrNull { ageDays >= it.fromDays }
    }
}

data class BandResult(val band: RetentionBand, val answered: Int, val remembered: Int, val predicted: Double) {
    val actual: Double get() = if (answered == 0) 0.0 else remembered.toDouble() / answered
}

/** A word chosen for a check, with its age and the schedule's estimate at the time of choosing. */
data class ProbeItem(val state: ReviewState, val ageDays: Int, val predicted: Double)

/**
 * Chooses the words for a retention check and sums up the answers. A check is offered at most once a week
 * per language and holds a few words, so it stays short; its answers are also ordinary reviews.
 */
object RetentionProbe {
    const val ITEMS = 5
    const val EVERY_DAYS = 7
    /** A word reviewed in the last few days would measure short-term memory, not retention. */
    const val QUIET_DAYS = 3
    /** Results are kept for this many checks per language, oldest dropped first. */
    const val KEEP = 300
    /** At least this many answers in a band before its share is shown as a number. */
    const val MIN_FOR_SHARE = 5

    fun nextCheckAt(history: List<RetentionCheck>, language: LanguageCode): Long =
        history.filter { it.language == language }.maxOfOrNull { it.atMillis }?.let { it + EVERY_DAYS * MILLIS_PER_DAY } ?: 0L

    /**
     * Up to [ITEMS] words from [states] that were first reviewed a week or more ago ([firstReviewedAt]), were
     * not reviewed in the last [QUIET_DAYS] days, and can be recalled by writing ([eligible]). Words are taken
     * from each age band in turn, so older words are represented even when most words are recent.
     */
    fun pick(
        states: List<ReviewState>, firstReviewedAt: Map<String, Long>, eligible: Set<String>, nowMillis: Long,
        estimate: (ReviewState) -> Double, random: Random,
    ): List<ProbeItem> {
        val byBand = states.asSequence()
            .filter { it.phase != ReviewPhase.NEW && it.itemId in eligible }
            .filter { s -> s.lastReviewedAtMillis?.let { nowMillis - it >= QUIET_DAYS * MILLIS_PER_DAY } == true }
            .mapNotNull { s -> firstReviewedAt[s.itemId]?.let { first -> s to ((nowMillis - first) / MILLIS_PER_DAY).toInt() } }
            .mapNotNull { (s, age) -> RetentionBand.of(age)?.let { band -> band to ProbeItem(s, age, estimate(s)) } }
            .groupBy({ it.first }, { it.second })
            .mapValues { (_, items) -> items.shuffled(random).toMutableList() }
        val picked = mutableListOf<ProbeItem>()
        while (picked.size < ITEMS && byBand.values.any { it.isNotEmpty() }) {
            for (band in RetentionBand.entries.reversed()) {
                val pool = byBand[band] ?: continue
                if (pool.isNotEmpty() && picked.size < ITEMS) picked += pool.removeAt(0)
            }
        }
        return picked.shuffled(random)
    }

    /** Answers per age band for [language], with the share remembered and the share the schedule expected. */
    fun summary(history: List<RetentionCheck>, language: LanguageCode): List<BandResult> =
        history.filter { it.language == language }
            .mapNotNull { c -> RetentionBand.of(c.ageDays)?.let { it to c } }
            .groupBy({ it.first }, { it.second })
            .map { (band, checks) -> BandResult(band, checks.size, checks.count { it.correct }, checks.map { it.predicted }.average()) }
            .sortedBy { it.band.ordinal }

    /** Appends [new] and keeps the latest [KEEP] answers for each language. */
    fun append(history: List<RetentionCheck>, new: List<RetentionCheck>): List<RetentionCheck> =
        (history + new).groupBy { it.language }.values.flatMap { it.sortedBy { c -> c.atMillis }.takeLast(KEEP) }.sortedBy { it.atMillis }
}
