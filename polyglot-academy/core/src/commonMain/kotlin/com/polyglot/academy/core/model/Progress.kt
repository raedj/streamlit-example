package com.polyglot.academy.core.model

import kotlinx.serialization.Serializable

/** Learner self-rating after recalling an item, used by the spaced-repetition scheduler. */
@Serializable
enum class RecallRating { AGAIN, HARD, GOOD, EASY }

@Serializable
enum class ReviewPhase { NEW, LEARNING, REVIEW, RELEARNING }

/** Scheduling state for one reviewable item (vocabulary or saved phrase). */
@Serializable
data class ReviewState(
    val itemId: String,
    val language: LanguageCode,
    val phase: ReviewPhase = ReviewPhase.NEW,
    /** SM-2 ease factor, kept within [1.3, 3.0]. */
    val ease: Double = 2.5,
    val intervalDays: Double = 0.0,
    /** Index into learning steps while in LEARNING/RELEARNING. */
    val learningStep: Int = 0,
    val repetitions: Int = 0,
    val lapses: Int = 0,
    val lastReviewedAtMillis: Long? = null,
    val dueAtMillis: Long = 0,
    val totalReviews: Int = 0,
    val correctReviews: Int = 0,
    /** FSRS stability in days (REC-006); null until the item's first review under this version. */
    val stability: Double? = null,
    /** FSRS difficulty 1..10; null like [stability]. */
    val difficulty: Double? = null,
) {
    val memory: com.polyglot.academy.core.srs.Memory?
        get() = if (stability != null && difficulty != null) com.polyglot.academy.core.srs.Memory(stability, difficulty) else null
    val isLeech: Boolean get() = lapses >= 6
    /** A sentence or grammar item rather than a word, so it does not count in word totals. */
    val isSentenceCard: Boolean get() = itemId.startsWith(SENTENCE_CARD_PREFIX)
    companion object { const val SENTENCE_CARD_PREFIX = "sentence:" }
}

@Serializable
data class ReviewLog(
    val itemId: String,
    val reviewedAtMillis: Long,
    val rating: RecallRating,
    val previousIntervalDays: Double,
    val newIntervalDays: Double,
    val responseMillis: Long?,
)

/** One answered exercise. */
@Serializable
data class ExerciseAttempt(
    val id: String,
    val lessonId: String?,
    val exerciseId: String,
    val language: LanguageCode,
    val skill: Skill,
    val difficulty: Int,
    val correct: Boolean,
    /** 0..1, for partially-correct answers (e.g. dictation similarity). */
    val score: Double,
    val responseMillis: Long,
    val hintsUsed: Int,
    val answeredAtMillis: Long,
    val userAnswer: String,
)

@Serializable
enum class ErrorSeverity {
    /** Spelling/accent slip; meaning still clear. */
    MINOR,
    /** Grammatical error; meaning recoverable. */
    MODERATE,
    /** Changes or obscures meaning. */
    MEANING_CHANGING,
}

@Serializable
data class Mistake(
    val id: String,
    val language: LanguageCode,
    val skill: Skill,
    val sourceId: String,
    val prompt: String,
    val userAnswer: String,
    val correctAnswer: String,
    val explanation: String?,
    val severity: ErrorSeverity,
    val category: String,
    val occurredAtMillis: Long,
    val resolved: Boolean = false,
    val occurrences: Int = 1,
) {
    /** Logged from an AI tutor's correction: kept for the coach's recurring difficulties, but only a suggestion. */
    val fromConversation: Boolean get() = sourceId.startsWith(CONVERSATION_SOURCE)
    /** Counts as an open mistake to review: not resolved, and not an AI suggestion (REC-005). */
    val countsAsOpen: Boolean get() = !resolved && !fromConversation
    companion object { const val CONVERSATION_SOURCE = "conversation:" }
}

@Serializable
enum class SessionKind { LESSON, REVIEW, CONVERSATION, READING, LISTENING, WRITING, PRONUNCIATION, ASSESSMENT, RELAXATION, MEDIA, WORD_TEST, SPEED }

@Serializable
data class StudySession(
    val id: String,
    val language: LanguageCode,
    val kind: SessionKind,
    val referenceId: String?,
    val startedAtMillis: Long,
    val endedAtMillis: Long?,
    val activeSeconds: Int,
    val itemsCompleted: Int,
    val itemsCorrect: Int,
    val completed: Boolean,
)

@Serializable
data class LessonProgress(
    val lessonId: String,
    val language: LanguageCode,
    val bestScore: Double,
    val completions: Int,
    val lastCompletedAtMillis: Long?,
    /** Index of the next exercise if the lesson was interrupted. */
    val resumeIndex: Int = 0,
) {
    /** Enough to open the next lesson. Says nothing about what stays; see [com.polyglot.academy.core.learning.LessonStanding]. */
    val passed: Boolean get() = bestScore >= PASS_THRESHOLD
    companion object { const val PASS_THRESHOLD = 0.7 }
}

@Serializable
data class AssessmentResult(
    val id: String,
    val language: LanguageCode,
    val kind: AssessmentKind,
    val takenAtMillis: Long,
    val estimatedLevel: CefrLevel,
    /** Lower and upper bounds of the estimate. */
    val levelLow: CefrLevel,
    val levelHigh: CefrLevel,
    val skillScores: Map<Skill, Double>,
    val questionsAnswered: Int,
    val correctAnswers: Int,
)

@Serializable
enum class AssessmentKind { DIAGNOSTIC, PROGRESS_CHECK }

@Serializable
data class Achievement(
    val id: String,
    val unlockedAtMillis: Long,
)
