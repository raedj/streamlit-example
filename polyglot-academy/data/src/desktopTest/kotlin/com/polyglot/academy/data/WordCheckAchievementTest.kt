package com.polyglot.academy.data

import com.polyglot.academy.core.assessment.WordCheck
import com.polyglot.academy.core.model.LanguageCode
import com.polyglot.academy.core.service.AppServices
import com.polyglot.academy.core.service.AchievementService
import com.polyglot.academy.core.util.FixedTimeSource
import com.polyglot.academy.core.util.SequentialIdGenerator
import io.ktor.client.HttpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** ARC-05: a Word Check saved through the service gives the assessment achievement, as the placement test does. */
class WordCheckAchievementTest {
    private val clock = FixedTimeSource(1_761_300_000_000L)
    private val store = SqlStore(createJvmDriver(), Dispatchers.IO, TimeZone.UTC, clock)
    private val app = AppServices(store, FakePlatform(), HttpClient(), clock, SequentialIdGenerator())

    @Test fun aWordCheckGivesTheAssessmentAchievementAndReturnsTheFirstOne() = runBlocking {
        val first = WordCheck.result("w1", LanguageCode.ENGLISH, 1_000L, emptyList())
        assertNull(app.assessments.recordWordCheck(first))
        assertTrue(store.achievements.first().any { it.id == AchievementService.PLACEMENT_DONE }, "no achievement for the Word Check")
        val second = WordCheck.result("w2", LanguageCode.ENGLISH, 2_000L, emptyList())
        assertEquals("w1", app.assessments.recordWordCheck(second)?.id)
        assertEquals(2, store.assessments(LanguageCode.ENGLISH).first().size)
    }
}
