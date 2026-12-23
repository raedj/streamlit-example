package com.polyglot.academy.data

import com.polyglot.academy.core.model.LanguageCode
import com.polyglot.academy.core.model.LessonDifficulty
import com.polyglot.academy.core.service.AppServices
import com.polyglot.academy.core.util.FixedTimeSource
import com.polyglot.academy.core.util.SequentialIdGenerator
import io.ktor.client.HttpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The optional question after a lesson (ADVISORY_BOARD REC-023), against the real database. */
class LessonFeedbackServiceTest {
    private val clock = FixedTimeSource(1_761_300_000_000L)
    private val store = SqlStore(createJvmDriver(), Dispatchers.IO, TimeZone.UTC, clock)
    private val app = AppServices(store, FakePlatform(), HttpClient(), clock, SequentialIdGenerator())
    private val en = LanguageCode.ENGLISH

    @Test
    fun aRatingCanBeChangedAndGivenANote() = runBlocking<Unit> {
        app.lessonFeedback.note("en_l_greetings", "ignored without a rating")
        assertTrue(app.lessonFeedback.all().isEmpty())
        app.lessonFeedback.rate("en_l_greetings", en, LessonDifficulty.HARD, 0.6)
        app.lessonFeedback.rate("en_l_greetings", en, LessonDifficulty.RIGHT, 0.6)
        assertEquals(listOf(LessonDifficulty.RIGHT), app.lessonFeedback.all().map { it.difficulty }, "a second tap changes the rating")
        app.lessonFeedback.note("en_l_greetings", "  The audio\nwas fast  ")
        assertEquals("The audio was fast", app.lessonFeedback.all().single().note)
        // A later visit is a new rating.
        clock.advanceDays(1.0)
        app.lessonFeedback.rate("en_l_greetings", en, LessonDifficulty.EASY, 0.9)
        assertEquals(2, app.lessonFeedback.all().size)
    }

    @Test
    fun ratingsGoIntoTheExportFileEvenWithTheScreenLogOff() = runBlocking<Unit> {
        app.lessonFeedback.rate("en_l_greetings", en, LessonDifficulty.HARD, 0.456)
        app.lessonFeedback.note("en_l_greetings", "Too many new words")
        val json = app.usage.exportJson(emptyList())
        assertTrue("\"lesson_feedback\"" in json && "\"difficulty\": \"hard\"" in json && "Too many new words" in json, json)
        assertTrue("\"score\": 0.46" in json, json)
        assertTrue("\"usage_log_enabled\": false" in json)
        app.lessonFeedback.clear()
        assertFalse("Too many new words" in app.usage.exportJson(emptyList()))
    }
}
