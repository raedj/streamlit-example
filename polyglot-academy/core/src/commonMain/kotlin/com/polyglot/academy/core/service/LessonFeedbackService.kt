package com.polyglot.academy.core.service

import com.polyglot.academy.core.model.LanguageCode
import com.polyglot.academy.core.model.LessonDifficulty
import com.polyglot.academy.core.model.LessonFeedback
import com.polyglot.academy.core.repo.ProfileRepository
import com.polyglot.academy.core.util.TimeSource

/**
 * The optional question after a lesson: easy, about right or hard, and a note (ADVISORY_BOARD REC-023).
 * Kept on the device with the settings; it goes into the tester's export file only when they export it.
 * Nothing is sent anywhere.
 */
class LessonFeedbackService(private val settings: ProfileRepository, private val clock: TimeSource) {
    suspend fun all(): List<LessonFeedback> = settings.currentSettings().lessonFeedback

    /** Records a rating; a second tap on the same lesson's summary changes it instead of adding another. */
    suspend fun rate(lessonId: String, language: LanguageCode, difficulty: LessonDifficulty, score: Double) = settings.updateSettings { s ->
        val now = clock.nowMillis()
        val list = s.lessonFeedback
        val last = list.lastOrNull()
        val updated = if (last != null && last.lessonId == lessonId && now - last.createdAtMillis < SAME_VISIT_MS) list.dropLast(1) + last.copy(difficulty = difficulty)
        else list + LessonFeedback(lessonId, language, difficulty, score.coerceIn(0.0, 1.0), createdAtMillis = now)
        s.copy(lessonFeedback = updated.takeLast(MAX_ENTRIES))
    }

    /** Adds the learner's note to their latest rating of [lessonId]; nothing happens without a rating. */
    suspend fun note(lessonId: String, text: String) = settings.updateSettings { s ->
        val i = s.lessonFeedback.indexOfLast { it.lessonId == lessonId }
        if (i < 0) return@updateSettings s
        val clean = text.replace(Regex("[\\r\\n\\t]+"), " ").trim().take(MAX_NOTE)
        s.copy(lessonFeedback = s.lessonFeedback.toMutableList().also { it[i] = it[i].copy(note = clean) })
    }

    suspend fun clear() = settings.updateSettings { it.copy(lessonFeedback = emptyList()) }

    companion object {
        const val MAX_ENTRIES = 500
        const val MAX_NOTE = 500
        const val SAME_VISIT_MS = 60 * 60 * 1000L
    }
}
