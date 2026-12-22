package com.polyglot.academy.core.service

import com.polyglot.academy.core.model.LanguageCode
import com.polyglot.academy.core.model.LessonDifficulty
import com.polyglot.academy.core.model.LessonFeedback
import com.polyglot.academy.core.repo.ActivityRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import com.polyglot.academy.core.util.TimeSource

/**
 * The optional question after a lesson: easy, about right or hard, and a note (ADVISORY_BOARD REC-023).
 * Kept on the device with the settings; it goes into the tester's export file only when they export it.
 * Nothing is sent anywhere.
 */
class LessonFeedbackService(private val activity: ActivityRepository, private val clock: TimeSource) {
    /** Oldest first. */
    val entries: Flow<List<LessonFeedback>> get() = activity.lessonFeedback

    suspend fun all(): List<LessonFeedback> = activity.lessonFeedback.first()

    /** Records a rating; a second tap on the same lesson's summary changes it instead of adding another. */
    suspend fun rate(lessonId: String, language: LanguageCode, difficulty: LessonDifficulty, score: Double) {
        val now = clock.nowMillis()
        val last = activity.latestLessonFeedback()
        val entry = if (last != null && last.lessonId == lessonId && now - last.createdAtMillis < SAME_VISIT_MS) last.copy(difficulty = difficulty)
        else LessonFeedback(lessonId, language, difficulty, score.coerceIn(0.0, 1.0), createdAtMillis = now)
        activity.saveLessonFeedback(entry, MAX_ENTRIES)
    }

    /** Adds the learner's note to their latest rating of [lessonId]; nothing happens without a rating. */
    suspend fun note(lessonId: String, text: String) {
        val latest = activity.latestLessonFeedback(lessonId) ?: return
        val clean = text.replace(Regex("[\\r\\n\\t]+"), " ").trim().take(MAX_NOTE)
        activity.saveLessonFeedback(latest.copy(note = clean), MAX_ENTRIES)
    }

    suspend fun clear() = activity.clearLessonFeedback()

    companion object {
        const val MAX_ENTRIES = 500
        const val MAX_NOTE = 500
        const val SAME_VISIT_MS = 60 * 60 * 1000L
    }
}
