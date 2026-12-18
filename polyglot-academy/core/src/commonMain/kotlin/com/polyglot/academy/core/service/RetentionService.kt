package com.polyglot.academy.core.service

import com.polyglot.academy.core.analytics.BandResult
import com.polyglot.academy.core.analytics.RetentionCheck
import com.polyglot.academy.core.analytics.RetentionProbe
import com.polyglot.academy.core.model.LanguageCode
import com.polyglot.academy.core.model.RecallRating
import com.polyglot.academy.core.repo.ProfileRepository
import com.polyglot.academy.core.repo.ReviewRepository
import com.polyglot.academy.core.srs.SpacedRepetitionScheduler
import com.polyglot.academy.core.util.TimeSource
import kotlinx.coroutines.flow.first
import kotlin.random.Random

/** A word in a retention check: the review card to answer, with its age and the schedule's estimate. */
data class RetentionCard(val card: ReviewCard, val ageDays: Int, val predicted: Double)

/** What the progress screen shows: whether a check is ready, when the next one is, and the results so far. */
data class RetentionStatus(val ready: Boolean, val nextAtMillis: Long, val candidates: Int, val bands: List<BandResult>)

/**
 * Weekly retention checks (ADVISORY_BOARD REC-004): a few words learned a week or more ago are recalled by
 * writing, and the share remembered is shown next to the schedule's estimate. An answer is also an ordinary
 * review of the word, so the schedule treats it like any other review and nothing is counted twice.
 */
class RetentionService(
    private val reviews: ReviewRepository,
    private val profiles: ProfileRepository,
    private val reviewService: ReviewService,
    private val scheduler: SpacedRepetitionScheduler,
    private val clock: TimeSource,
) {
    suspend fun status(language: LanguageCode): RetentionStatus {
        val history = profiles.currentProfile().retentionChecks
        val next = RetentionProbe.nextCheckAt(history, language)
        val candidates = if (clock.nowMillis() >= next) pick(language, Random(0)).size else 0
        return RetentionStatus(candidates >= MIN_ITEMS, next, candidates, RetentionProbe.summary(history, language))
    }

    /** The words for a check now, or an empty list when none is due or too few words are old enough. */
    suspend fun build(language: LanguageCode, random: Random = Random(clock.nowMillis())): List<RetentionCard> {
        if (clock.nowMillis() < RetentionProbe.nextCheckAt(profiles.currentProfile().retentionChecks, language)) return emptyList()
        return pick(language, random).takeIf { it.size >= MIN_ITEMS }.orEmpty()
    }

    private suspend fun pick(language: LanguageCode, random: Random): List<RetentionCard> {
        val now = clock.nowMillis()
        val states = reviews.states(language).first()
        // Only words written from their meaning are checked; sentences and saved phrases are left out.
        val cards = reviewService.cards(language, states).filter { it.recallAnswers.isNotEmpty() && it.exercise == null }.associateBy { it.state.itemId }
        val items = RetentionProbe.pick(states, reviews.firstReviewedAt(language), cards.keys, now, { scheduler.estimatedRetention(it, now) }, random)
        return items.mapNotNull { p -> cards[p.state.itemId]?.let { RetentionCard(it, p.ageDays, p.predicted) } }
    }

    /** Records one answer: an ordinary review of the word, and a line in the retention results. */
    suspend fun answer(item: RetentionCard, rating: RecallRating, responseMillis: Long?) {
        reviewService.rate(item.card, rating, responseMillis)
        val check = RetentionCheck(item.card.state.itemId, item.card.state.language, clock.nowMillis(), item.ageDays, item.predicted, rating != RecallRating.AGAIN)
        profiles.updateProfile { it.copy(retentionChecks = RetentionProbe.append(it.retentionChecks, listOf(check))) }
    }

    companion object {
        /** Fewer old words than this and the check waits: a two-word check says little. */
        const val MIN_ITEMS = 3
    }
}
