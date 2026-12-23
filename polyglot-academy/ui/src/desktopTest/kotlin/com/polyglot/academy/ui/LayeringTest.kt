package com.polyglot.academy.ui

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * ARC-05: screens reach learning data through services, which also give achievements and keep counts.
 * The direct `services.store` calls left are listed here; the list may only shrink. When one is moved into a
 * service, lower its number. A new direct call fails this test: add a service method instead.
 * What is left (2026-12-22) is reading flows and saving profile or settings changes.
 */
class LayeringTest {
    private val root = File("src/commonMain/kotlin/com/polyglot/academy/ui")
    private val allowed = mapOf(
        "feature/assessment/Assessment.kt" to 1,
        "feature/home/Home.kt" to 1,
        "feature/learn/Courses.kt" to 5,
        "feature/lesson/LessonPlayer.kt" to 4,
        "feature/me/Library.kt" to 13,
        "feature/me/Me.kt" to 4,
        "feature/onboarding/Onboarding.kt" to 3,
        "feature/plan/Plan.kt" to 1,
        "feature/practice/Characters.kt" to 2,
        "feature/practice/Letters.kt" to 1,
        "feature/practice/Review.kt" to 2,
        "feature/practice/Stories.kt" to 1,
        "feature/practice/WordLists.kt" to 1,
        "feature/progress/Progress.kt" to 1,
        "feature/settings/Settings.kt" to 24,
        "feature/settings/VoiceSettings.kt" to 2,
        "feature/tutor/Tutors.kt" to 5,
    )

    @Test fun screensDoNotGainDirectStoreCalls() {
        assertTrue(root.isDirectory, "UI sources not found from ${File(".").absolutePath}")
        val found = File(root, "feature").walkTopDown().filter { it.extension == "kt" }
            .associate { it.relativeTo(root).invariantSeparatorsPath to Regex("""services\.store\b""").findAll(it.readText()).count() }
            .filterValues { it > 0 }
        assertEquals(allowed, found, "direct store calls changed; see the comment on this test")
    }
}
