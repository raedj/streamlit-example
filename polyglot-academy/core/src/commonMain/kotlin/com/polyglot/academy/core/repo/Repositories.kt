package com.polyglot.academy.core.repo

import com.polyglot.academy.core.ai.ProviderConfig
import com.polyglot.academy.core.ai.ProviderId
import com.polyglot.academy.core.model.Achievement
import com.polyglot.academy.core.model.AppSettings
import com.polyglot.academy.core.model.AssessmentResult
import com.polyglot.academy.core.model.Bookmark
import com.polyglot.academy.core.model.Conversation
import com.polyglot.academy.core.model.ConversationTurn
import com.polyglot.academy.core.model.ExerciseAttempt
import com.polyglot.academy.core.model.ImportedMaterial
import com.polyglot.academy.core.model.LanguageCode
import com.polyglot.academy.core.model.LearnerProfile
import com.polyglot.academy.core.model.LessonProgress
import com.polyglot.academy.core.model.Mistake
import com.polyglot.academy.core.model.Note
import com.polyglot.academy.core.model.ReviewLog
import com.polyglot.academy.core.model.ReviewState
import com.polyglot.academy.core.model.SavedPhrase
import com.polyglot.academy.core.model.StudySession
import com.polyglot.academy.core.model.VocabularyItem
import com.polyglot.academy.core.planner.DailyPlan
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate

interface ProfileRepository {
    val profile: Flow<LearnerProfile>
    val settings: Flow<AppSettings>
    suspend fun currentProfile(): LearnerProfile
    suspend fun currentSettings(): AppSettings
    suspend fun updateProfile(transform: (LearnerProfile) -> LearnerProfile)
    suspend fun updateSettings(transform: (AppSettings) -> AppSettings)
}

/** Answers counted, and how many were right (ARC-09). */
data class Tally(val total: Int, val correct: Int)

interface ProgressRepository {
    fun attempts(language: LanguageCode): Flow<List<ExerciseAttempt>>
    suspend fun recentAttempts(language: LanguageCode, limit: Int): List<ExerciseAttempt>
    /** Answers per skill in [language] (ARC-09). */
    suspend fun skillTallies(language: LanguageCode): Map<com.polyglot.academy.core.model.Skill, Tally>
    /** Answers in [language] from [fromMillis] until before [untilMillis]. */
    suspend fun tallyBetween(language: LanguageCode, fromMillis: Long, untilMillis: Long): Tally
    /** The latest [limit] answers in [skill], oldest first. */
    suspend fun latestAttempts(language: LanguageCode, skill: com.polyglot.academy.core.model.Skill, limit: Int): List<ExerciseAttempt>
    suspend fun recordAttempt(attempt: ExerciseAttempt)

    fun sessions(language: LanguageCode): Flow<List<StudySession>>
    suspend fun upsertSession(session: StudySession)

    fun lessonProgress(language: LanguageCode): Flow<Map<String, LessonProgress>>
    suspend fun saveLessonProgress(progress: LessonProgress)

    fun mistakes(language: LanguageCode): Flow<List<Mistake>>
    suspend fun recordMistake(mistake: Mistake)
    suspend fun resolveMistake(id: String)

    fun assessments(language: LanguageCode): Flow<List<AssessmentResult>>
    suspend fun saveAssessment(result: AssessmentResult)

    val achievements: Flow<List<Achievement>>
    suspend fun unlock(achievement: Achievement): Boolean
}

interface ReviewRepository {
    fun states(language: LanguageCode): Flow<List<ReviewState>>
    suspend fun state(itemId: String): ReviewState?
    /** How many items of [language] are due at [nowMillis] (ARC-09). */
    suspend fun dueCount(language: LanguageCode, nowMillis: Long): Int
    /** Up to [limit] items due at [nowMillis] in one of [phases], earliest first (ARC-09). */
    suspend fun dueStates(language: LanguageCode, nowMillis: Long, phases: Set<com.polyglot.academy.core.model.ReviewPhase>, limit: Int): List<ReviewState>
    suspend fun save(state: ReviewState, log: ReviewLog?)
    suspend fun reviewCount(language: LanguageCode): Int
    /** The saved review log of [language], oldest first. */
    suspend fun logs(language: LanguageCode): List<ReviewLog>
    /** When each item in [language] was first reviewed, from the review log (removed items included). */
    suspend fun firstReviewedAt(language: LanguageCode): Map<String, Long>
    /** Removes the item from the reviews; its review log stays, so past statistics do not change. */
    suspend fun remove(itemId: String)
}

interface VocabularyRepository {
    /** User-created or imported vocabulary (built-in entries come from the curriculum). */
    fun userVocabulary(language: LanguageCode): Flow<List<VocabularyItem>>
    suspend fun addVocabulary(item: VocabularyItem)
    suspend fun removeVocabulary(id: String)
    fun savedPhrases(language: LanguageCode): Flow<List<SavedPhrase>>
    suspend fun savePhrase(phrase: SavedPhrase)
    suspend fun removePhrase(id: String)
}

interface ConversationRepository {
    fun conversations(language: LanguageCode): Flow<List<Conversation>>
    fun turns(conversationId: String): Flow<List<ConversationTurn>>
    suspend fun upsertConversation(conversation: Conversation)
    suspend fun addTurn(turn: ConversationTurn)
    suspend fun learnerTurnCount(language: LanguageCode): Int
    /** All learner turns in [language], oldest first (for speaking metrics). */
    suspend fun learnerTurns(language: LanguageCode): List<ConversationTurn>
}

interface LibraryRepository {
    fun materials(language: LanguageCode?): Flow<List<ImportedMaterial>>
    suspend fun upsertMaterial(material: ImportedMaterial)
    suspend fun deleteMaterial(id: String)
    fun notes(): Flow<List<Note>>
    suspend fun upsertNote(note: Note)
    suspend fun deleteNote(id: String)
    fun bookmarks(): Flow<List<Bookmark>>
    suspend fun toggleBookmark(bookmark: Bookmark): Boolean
}

/** Stories the learner had an AI write; built-in stories live in the curriculum. */
interface StoryRepository {
    fun stories(language: LanguageCode): Flow<List<com.polyglot.academy.core.model.ReadingPassage>>
    suspend fun saveStory(story: com.polyglot.academy.core.model.ReadingPassage)
    suspend fun deleteStory(id: String)
}

interface ProviderConfigRepository {
    val configs: Flow<Map<ProviderId, ProviderConfig>>
    suspend fun current(): Map<ProviderId, ProviderConfig>
    suspend fun save(config: ProviderConfig)
    /** Reads, changes and writes one provider's settings in one transaction, so parallel changes are not lost (ARC-06). */
    suspend fun update(id: ProviderId, change: (ProviderConfig) -> ProviderConfig)
    val preferredProvider: Flow<ProviderId?>
    suspend fun setPreferred(id: ProviderId?)
}

interface PlanRepository {
    fun plan(language: LanguageCode, date: LocalDate): Flow<DailyPlan?>
    suspend fun savePlan(language: LanguageCode, plan: DailyPlan)
    suspend fun activeDates(language: LanguageCode): Set<LocalDate>
}

/** Secrets (API keys). Implementations must use platform protection (Android Keystore). */
/** A stored secret as read back: absent, readable, or present but no longer readable on this device (ENG-15). */
sealed interface SecretRead {
    data object Missing : SecretRead
    data class Present(val value: String) : SecretRead
    data object Unreadable : SecretRead
}

interface SecretStore {
    /** The value, or null when it is missing or cannot be read; [read] tells the two apart. */
    suspend fun get(key: String): String?
    suspend fun read(key: String): SecretRead = get(key)?.let { SecretRead.Present(it) } ?: SecretRead.Missing
    suspend fun put(key: String, value: String)
    suspend fun remove(key: String)
    suspend fun keys(): Set<String>
    /** Human-readable description of how secrets are protected on this platform. */
    val protectionDescription: String
}

/** Erases all user data across stores. Implemented by the data layer. */
/** Result of restoring an export. */
data class RestoreReport(val formatVersion: Int, val counts: Map<String, Int>, val skipped: Int)

class RestoreException(message: String) : Exception(message)

/**
 * Records that grow with use (ARC-02), each kept in its own table so that adding one does not rewrite the
 * settings document: content reports, ratings after lessons, screen counts and daily cloud AI use.
 */
interface ActivityRepository {
    /** Newest first. */
    val contentReports: Flow<List<com.polyglot.academy.core.model.ContentReport>>
    suspend fun addContentReport(report: com.polyglot.academy.core.model.ContentReport, keep: Int)
    suspend fun deleteContentReport(id: String)
    suspend fun clearContentReports()

    /** Oldest first. */
    val lessonFeedback: Flow<List<com.polyglot.academy.core.model.LessonFeedback>>
    suspend fun latestLessonFeedback(lessonId: String? = null): com.polyglot.academy.core.model.LessonFeedback?
    /** Adds [feedback], or replaces the rating of the same lesson made at the same moment, and keeps the newest [keep]. */
    suspend fun saveLessonFeedback(feedback: com.polyglot.academy.core.model.LessonFeedback, keep: Int)
    suspend fun clearLessonFeedback()

    /** Day ("2026-12-22") to event to count. */
    val usageDays: Flow<Map<String, Map<String, Int>>>
    suspend fun countUsage(day: String, event: String, keepDays: Int)
    suspend fun clearUsage()

    /** Day to cloud AI use. */
    val cloudDays: Flow<Map<String, com.polyglot.academy.core.ai.CloudDay>>
    suspend fun cloudDay(day: String): com.polyglot.academy.core.ai.CloudDay
    /** Changes one day's use in a single transaction and keeps the newest [keepDays] days. */
    suspend fun updateCloudDay(day: String, keepDays: Int, change: (com.polyglot.academy.core.ai.CloudDay) -> com.polyglot.academy.core.ai.CloudDay)
}

interface DataLifecycle {
    /**
     * The learner's data as JSON (format v3). [includeActivity] adds the records of [ActivityRepository]; sync
     * leaves them out, because they belong to this device, as the settings do.
     */
    suspend fun exportJson(includeConversations: Boolean, includeNotes: Boolean, includeActivity: Boolean = true): String
    /**
     * Replaces all local learning data with the content of an export (format v1, v2 or v3). Runs in a
     * single transaction: on any error nothing is changed. Cloud AI is switched off afterwards so
     * the learner re-confirms consent on this device. Never contains secrets.
     */
    suspend fun importJson(json: String): RestoreReport
    suspend fun deleteAllData()
    suspend fun deleteConversations()
    suspend fun deleteImportedMaterials()
}

/** Every repository in one place; implemented by the data layer. */
interface LearningStore : ProfileRepository, ProgressRepository, ReviewRepository, VocabularyRepository, ConversationRepository,
    LibraryRepository, ProviderConfigRepository, PlanRepository, StoryRepository, ActivityRepository, DataLifecycle

/** Volatile secret store for tests and the desktop harness. Never use for real credentials on a device. */
class InMemorySecretStore : SecretStore {
    private val map = mutableMapOf<String, String>()
    override suspend fun get(key: String) = map[key]
    override suspend fun put(key: String, value: String) { map[key] = value }
    override suspend fun remove(key: String) { map.remove(key) }
    override suspend fun keys() = map.keys.toSet()
    override val protectionDescription = "In memory only (not persisted)"
}
