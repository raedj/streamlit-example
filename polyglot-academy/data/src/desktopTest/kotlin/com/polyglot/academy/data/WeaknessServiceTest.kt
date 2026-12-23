package com.polyglot.academy.data

import com.polyglot.academy.core.content.Curriculum
import com.polyglot.academy.core.learning.Weakness
import com.polyglot.academy.core.model.LanguageCode
import com.polyglot.academy.core.service.AppServices
import com.polyglot.academy.core.service.ExerciseOutcome
import com.polyglot.academy.core.util.FixedTimeSource
import com.polyglot.academy.core.util.SequentialIdGenerator
import io.ktor.client.HttpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** Weak-point suggestions against the real database (ADVISORY_BOARD REC-011). */
class WeaknessServiceTest {
    private val clock = FixedTimeSource(1_761_300_000_000L)
    private val store = SqlStore(createJvmDriver(), Dispatchers.IO, TimeZone.UTC, clock)
    private val app = AppServices(store, FakePlatform(), HttpClient(), clock, SequentialIdGenerator())
    private val en = LanguageCode.ENGLISH
    private val lesson = Curriculum.of(en).lessons.first { l -> l.grammarTopicId != null && l.exercises.count(Weakness::practisesGrammar) >= 3 }
    private val exercises = lesson.exercises.filter(Weakness::practisesGrammar)

    private suspend fun answerWrong(i: Int) =
        app.study.recordExercise(en, lesson.id, exercises[i], ExerciseOutcome(false, 0.0, "x"), "wrong", 1_000, 0, "p")

    @Test
    fun aSuggestionComesAfterThreeMistakesAndOnlyOnceADay() = runBlocking<Unit> {
        answerWrong(0); answerWrong(1)
        assertNull(app.weakness.suggestion(en))
        answerWrong(2)
        val weak = assertNotNull(app.weakness.suggestion(en))
        assertEquals("g:${lesson.grammarTopicId}", weak.key)
        assertEquals(exercises.take(3).map { it.id }.toSet(), app.weakness.session(en, weak.key).take(3).map { it.id }.toSet())
        app.weakness.finished(weak.key)
        assertNull(app.weakness.suggestion(en))
        // Mistakes made before the session no longer count, even the next day.
        clock.advanceDays(1.0)
        assertNull(app.weakness.suggestion(en))
        // New mistakes on the point bring it back. Repeating a mistake adds to the same record.
        answerWrong(0); answerWrong(0); answerWrong(1)
        assertNotNull(app.weakness.suggestion(en))
        // Exported and restored with the profile.
        assertEquals(setOf(weak.key), store.currentProfile().weakPractisedAt.keys)
    }
}
