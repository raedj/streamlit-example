package com.polyglot.academy.core.model

import kotlinx.serialization.Serializable

/** The coaching focus the learner chose for AI conversations. */
@Serializable
enum class CoachTrack { FLUENCY, BUSINESS, TRAVEL, EXAM }

@Serializable
enum class LearningGoal { TRAVEL, WORK, STUDY, EXAM, CONVERSATION, CULTURE, FAMILY, PERSONAL_GROWTH }

@Serializable
enum class LearningStyle { VISUAL, AUDITORY, READING_WRITING, CONVERSATIONAL, MIXED }

@Serializable
enum class ThemeMode { SYSTEM, LIGHT, DARK }

@Serializable
enum class CorrectionIntensity {
    /** Correct only errors that change meaning or block understanding. */
    GENTLE,
    /** Correct meaning-changing and recurring errors; mention minor ones briefly. */
    BALANCED,
    /** Correct every error found, with explanations. */
    THOROUGH,
}

/** Everything the learner chose during onboarding or later in settings. */
@Serializable
data class LearnerProfile(
    val displayName: String = "",
    /** Arabic by default on a new install; the learner can switch at the first step of onboarding. */
    val interfaceLanguage: LanguageCode = LanguageCode.ARABIC,
    val nativeLanguage: LanguageCode = LanguageCode.ARABIC,
    /** Preferred explanation language for grammar notes and corrections. */
    val explanationLanguage: LanguageCode = LanguageCode.ARABIC,
    val activeLearningLanguage: LanguageCode = LanguageCode.ENGLISH,
    val learningLanguages: List<LanguageEnrollment> = emptyList(),
    val goals: Set<LearningGoal> = emptySet(),
    val dailyMinutes: Int = 15,
    val learningStyle: LearningStyle = LearningStyle.MIXED,
    val correctionIntensity: CorrectionIntensity = CorrectionIntensity.BALANCED,
    /** "Talk freely": no corrections during a conversation, all of them in the summary at the end (ADVISORY_BOARD REC-018). */
    val talkFreely: Boolean = false,
    /** From level A2, the shared exercise instructions appear in the language being learned (ADVISORY_BOARD REC-012). */
    val immersion: Boolean = true,
    val preferredTutorId: String? = null,
    val includeRelaxation: Boolean = false,
    /** Points, daily quests and the streak on the home screen; progress is recorded either way. */
    val showPointsAndStreak: Boolean = true,
    val onboardingCompleted: Boolean = false,
    val skippedOnboardingSteps: Set<String> = emptySet(),
    /** Null until the learner picks a coaching track (on screen or in the first coaching session). */
    val coachTrack: CoachTrack? = null,
    /** Daily XP goal (see [com.polyglot.academy.core.gamification.XpRules.goalChoices]). */
    val dailyXpGoal: Int = 50,
    /** Streak freezes per learning language. */
    val streaks: Map<LanguageCode, com.polyglot.academy.core.gamification.StreakState> = emptyMap(),
    /** Interests used for AI-generated stories and conversation topics. */
    val interests: List<String> = emptyList(),
    /** Answers from retention checks (ADVISORY_BOARD REC-004), latest few hundred per language. */
    val retentionChecks: List<com.polyglot.academy.core.analytics.RetentionCheck> = emptyList(),
    /** When each weak topic was last practised in a weak-point session (ADVISORY_BOARD REC-011). */
    val weakPractisedAt: Map<String, Long> = emptyMap(),
) {
    fun enrollment(code: LanguageCode): LanguageEnrollment? = learningLanguages.firstOrNull { it.language == code }
    val activeEnrollment: LanguageEnrollment? get() = enrollment(activeLearningLanguage)
}

@Serializable
data class LanguageEnrollment(
    val language: LanguageCode,
    val variantId: String,
    /** Level the learner starts at (estimated or self-selected). */
    val startingLevel: CefrLevel,
    /** True when the level came from a diagnostic, false when self-selected. */
    val levelFromAssessment: Boolean,
    val targetLevel: CefrLevel = startingLevel.next(),
    val showTransliteration: Boolean = true,
    /** Hide the reading (pinyin, transliteration) for words already known, with a button to show it. */
    val hideReadingWhenKnown: Boolean = false,
    /** Mandarin: show traditional characters instead of simplified. */
    val useTraditionalCharacters: Boolean = false,
)

/** How much the app moves (MOT-04): as the phone says, always less, or always in full. */
@Serializable
enum class MotionPreference { SYSTEM, REDUCED, FULL }

@Serializable
data class AccessibilitySettings(
    /** The old on/off switch, still read from settings saved before [motion] existed: true there means REDUCED. */
    val reducedMotion: Boolean = false,
    /** The learner's choice; null until they make one. */
    val motion: MotionPreference? = null,
    val largerText: Boolean = false,
    val highContrast: Boolean = false,
    val hapticFeedback: Boolean = true,
    /** A short sound when an answer is checked (right or wrong). */
    val answerSounds: Boolean = true,
) {
    val motionPreference: MotionPreference get() = motion ?: if (reducedMotion) MotionPreference.REDUCED else MotionPreference.SYSTEM

    /** Whether to reduce motion, given whether the phone has its animations turned off. */
    fun reducesMotion(systemReduces: Boolean): Boolean = when (motionPreference) {
        MotionPreference.SYSTEM -> systemReduces
        MotionPreference.REDUCED -> true
        MotionPreference.FULL -> false
    }

    fun withMotion(choice: MotionPreference) = copy(motion = choice, reducedMotion = choice == MotionPreference.REDUCED)
}

@Serializable
data class SpeechSettings(
    val speechRate: Float = 1.0f,
    val autoPlayTutorReplies: Boolean = true,
    val pushToTalk: Boolean = true,
    val showTranscriptWhileListening: Boolean = true,
    val keepAudioRecordings: Boolean = false,
)

@Serializable
data class ReminderSettings(
    val enabled: Boolean = false,
    val hour: Int = 19,
    val minute: Int = 0,
    val days: Set<Int> = setOf(1, 2, 3, 4, 5, 6, 7),
    val quietHoursStart: Int = 22,
    val quietHoursEnd: Int = 7,
)

@Serializable
data class AppSettings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val accessibility: AccessibilitySettings = AccessibilitySettings(),
    val speech: SpeechSettings = SpeechSettings(),
    val reminders: ReminderSettings = ReminderSettings(),
    val privacy: PrivacySettings = PrivacySettings(),
    val showTranslationsByDefault: Boolean = true,
    val showHintsByDefault: Boolean = true,
    val voiceServices: VoiceServiceSettings = VoiceServiceSettings(),
    val sync: SyncSettings = SyncSettings(),
    /** Provider chosen for a feature (e.g. Claude for conversations, Gemini for reading photos); missing = the preferred provider. */
    val aiFeatureProviders: Map<com.polyglot.academy.core.ai.AiCapability, com.polyglot.academy.core.ai.ProviderId> = emptyMap(),
    /** Per feature, whether local models go first or alone (ADVISORY_BOARD REC-015); missing = as chosen. */
    /** Which algorithm sets review intervals (REC-006); SM-2 unless the learner switches. */
    val reviewAlgorithm: com.polyglot.academy.core.srs.ReviewAlgorithm = com.polyglot.academy.core.srs.ReviewAlgorithm.SM2,
    val aiRoutePreferences: Map<com.polyglot.academy.core.ai.AiCapability, com.polyglot.academy.core.ai.RoutePreference> = emptyMap(),
    val writingPractice: WritingPracticeState = WritingPracticeState(),
    /** Errors the learner reported in built-in content, kept on the device until exported or deleted. */
    val contentReports: List<ContentReport> = emptyList(),
    /** Where Arabic or Urdu letter writing was left, per language. */
    val letterPositions: Map<LanguageCode, Int> = emptyMap(),
    /** Opt-in screen counts for a trial with testers; off and empty by default (UsageLogService). */
    val usageLog: UsageLog = UsageLog(),
    /** Daily use of cloud AI and the learner's optional limits (ADVISORY_BOARD REC-016). */
    val cloudBudget: com.polyglot.academy.core.ai.CloudBudget = com.polyglot.academy.core.ai.CloudBudget(),
    /** Optional ratings after lessons, kept on the device until exported or deleted (ADVISORY_BOARD REC-023). */
    val lessonFeedback: List<LessonFeedback> = emptyList(),
)

@Serializable
enum class LessonDifficulty { EASY, RIGHT, HARD }

/** How hard a lesson felt to the learner, with an optional note they wrote. */
@Serializable
data class LessonFeedback(
    val lessonId: String,
    val language: LanguageCode,
    val difficulty: LessonDifficulty,
    /** Share of first answers right in the lesson, to compare felt and measured difficulty. */
    val score: Double,
    val note: String = "",
    val createdAtMillis: Long,
)

/** Per day, how often each screen was opened ("screen:Review" -> 3). No text, no content, no ids. */
@Serializable
data class UsageLog(
    val enabled: Boolean = false,
    val startedAtMillis: Long? = null,
    val days: Map<String, Map<String, Int>> = emptyMap(),
)

enum class ContentIssue { TRANSLATION, EXAMPLE, PRONUNCIATION, AMBIGUOUS_ANSWER, LEVEL, OTHER }

/** One reported problem in built-in content: which item, what is wrong, and the learner's note. */
@Serializable
data class ContentReport(
    val id: String,
    val language: LanguageCode,
    /** The content id (word, exercise, lesson) and the text shown, so a reviewer can find it. */
    val itemId: String,
    val itemText: String,
    val issue: ContentIssue,
    val note: String,
    val createdAtMillis: Long,
)

/** Where character writing practice was left, and the characters to practise again. */
@Serializable
data class WritingPracticeState(
    /** [MISSED] for the missed characters, 0 for the course characters, 1..10 for a word-list level. */
    val set: Int = 0,
    /** Null: follow the course setting for traditional characters. */
    val traditional: Boolean? = null,
    /** Position in each set, keyed by "set/traditional". */
    val positions: Map<String, Int> = emptyMap(),
    /** Characters whose last check was not right (shape or stroke order), most recent first. */
    val missed: List<String> = emptyList(),
) {
    fun position(set: Int, traditional: Boolean): Int = positions[key(set, traditional)] ?: 0
    fun withPosition(set: Int, traditional: Boolean, index: Int) = copy(positions = positions + (key(set, traditional) to index))

    /** Adds [c] to the missed characters when [right] is false, removes it when true. */
    fun checked(c: Char, right: Boolean): WritingPracticeState {
        val rest = missed - c.toString()
        return copy(missed = if (right) rest else (listOf(c.toString()) + rest).take(MAX_MISSED))
    }

    companion object {
        const val MISSED = -1
        const val MAX_MISSED = 30
        private fun key(set: Int, traditional: Boolean) = "$set/${if (traditional) "t" else "s"}"
    }
}

/** Encrypted sync through the learner's own WebDAV server. Password and passphrase are in the secure store. */
@Serializable
data class SyncSettings(
    val serverUrl: String = "",
    val username: String = "",
    val includeConversations: Boolean = true,
    val includeNotes: Boolean = true,
    val lastSyncAtMillis: Long? = null,
    /** Fingerprints of the local data and of the server copy at the last successful sync. */
    val lastLocalFingerprint: String? = null,
    val lastRemoteFingerprint: String? = null,
    /** Background sync; off until the learner turns it on. */
    val autoSync: Boolean = false,
    /** Background sync only on unmetered networks such as Wi-Fi. */
    val autoSyncUnmeteredOnly: Boolean = true,
    /** The last background attempt: a [com.polyglot.academy.core.service.SyncOutcome] name or "ERROR", and when. */
    val lastAutoResult: String? = null,
    val lastAutoAtMillis: Long? = null,
)

/** Optional cloud voice services. Keys are kept in the secure store, never here. */
@Serializable
data class VoiceServiceSettings(
    /** Azure AI Speech region for pronunciation scoring, e.g. "westeurope". Empty until set up. */
    val azureRegion: String = "",
    /** Realtime speech-to-speech model used with the OpenAI key. */
    val realtimeModel: String = "gpt-realtime",
    val realtimeVoice: String = "alloy",
)
