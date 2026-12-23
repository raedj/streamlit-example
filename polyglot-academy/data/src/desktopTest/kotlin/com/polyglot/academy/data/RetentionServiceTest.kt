package com.polyglot.academy.data

import com.polyglot.academy.core.analytics.RetentionBand
import com.polyglot.academy.core.content.Curriculum
import com.polyglot.academy.core.model.LanguageCode
import com.polyglot.academy.core.model.RecallRating
import com.polyglot.academy.core.service.AppServices
import com.polyglot.academy.core.util.FixedTimeSource
import com.polyglot.academy.core.util.SequentialIdGenerator
import io.ktor.client.HttpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.TimeZone
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Weekly retention checks (ADVISORY_BOARD REC-004) against the real database. */
class RetentionServiceTest {
    private val clock = FixedTimeSource(1_761_300_000_000L)
    private val store = SqlStore(createJvmDriver(), Dispatchers.IO, TimeZone.UTC, clock)
    private val app = AppServices(store, FakePlatform(), HttpClient(), clock, SequentialIdGenerator())
    private val en = LanguageCode.ENGLISH

    /** Learns [n] built-in words today: each is added and answered once. */
    private suspend fun learnWords(n: Int): List<String> {
        val ids = Curriculum.of(en).vocabularyById.keys.take(n)
        ids.forEach { app.reviews.addToReview(en, it) }
        app.reviews.cards(en, store.states(en).first()).forEach { app.reviews.rate(it, RecallRating.GOOD, 1_000) }
        return ids
    }

    @Test
    fun noCheckUntilWordsAreAWeekOld() = runBlocking<Unit> {
        learnWords(6)
        clock.advanceDays(3.0)
        assertFalse(app.retention.status(en).ready)
        assertTrue(app.retention.build(en).isEmpty())
    }

    @Test
    fun aCheckRecordsAnswersAsReviewsAndResultsThenWaitsAWeek() = runBlocking<Unit> {
        val learned = learnWords(6)
        assertEquals(learned.toSet(), store.firstReviewedAt(en).keys.intersect(learned.toSet()))
        clock.advanceDays(10.0)
        val status = app.retention.status(en)
        assertTrue(status.ready)
        val items = app.retention.build(en, Random(3))
        assertEquals(5, items.size)
        assertTrue(items.all { it.ageDays == 10 && it.predicted in 0.0..1.0 })
        val reviewsBefore = store.reviewCount(en)
        items.forEachIndexed { i, item -> app.retention.answer(item, if (i == 0) RecallRating.AGAIN else RecallRating.GOOD, 2_000) }
        // Each answer is an ordinary review of the word, and a line in the results.
        assertEquals(reviewsBefore + 5, store.reviewCount(en))
        val checks = store.currentProfile().retentionChecks
        assertEquals(5, checks.size)
        assertEquals(4, checks.count { it.correct })
        val band = app.retention.status(en).bands.single()
        assertEquals(RetentionBand.WEEK, band.band)
        assertEquals(4, band.remembered)
        // The next check comes a week later.
        assertFalse(app.retention.status(en).ready)
        assertTrue(app.retention.build(en).isEmpty())
        clock.advanceDays(7.0)
        assertTrue(app.retention.status(en).nextAtMillis <= clock.current)
    }

    @Test
    fun aRemovedWordKeepsItsFirstReviewDate() = runBlocking<Unit> {
        val id = learnWords(1).single()
        val first = store.firstReviewedAt(en).getValue(id)
        app.reviews.remove(id)
        assertEquals(first, store.firstReviewedAt(en)[id])
    }
}
