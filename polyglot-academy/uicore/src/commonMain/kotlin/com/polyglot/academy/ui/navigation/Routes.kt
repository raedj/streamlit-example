package com.polyglot.academy.ui.navigation

import com.polyglot.academy.core.ai.ProviderId
import com.polyglot.academy.core.model.LanguageCode

enum class Tab { HOME, LEARN, PRACTICE, TUTORS, ME }

/** The skills the Practice tab is grouped by (UX-11). */
enum class PracticeGroup { WORDS, LISTENING, SPEAKING, READING, WRITING, GRAMMAR }

enum class SettingsSection { APPEARANCE, LANGUAGES, LEARNING, SPEECH, ACCESSIBILITY, PRIVACY, PROVIDERS, VOICE, LOCAL_MODELS, REMINDERS, DATA, PERMISSIONS, HELP, ABOUT, LICENSES }

/** Every destination. Routes are plain data so the back stack can be saved across process death. */
sealed interface Route {
    data class TabRoot(val tab: Tab) : Route
    data class Courses(val trackId: String? = null) : Route
    data class LessonOverview(val lessonId: String) : Route
    data class LessonPlayer(val lessonId: String, val restart: Boolean = false) : Route
    /** The exercises for one skill, opened from the Practice tab. */
    data class Practice(val group: PracticeGroup) : Route
    data object Review : Route
    data object Mistakes : Route
    /** A weekly check of words learned a week or more ago (ADVISORY_BOARD REC-004). */
    data object RetentionCheck : Route
    /** A short session on one weak topic (ADVISORY_BOARD REC-011). */
    data class WeakSpot(val topicKey: String) : Route
    data object Grammar : Route
    data class GrammarTopic(val topicId: String) : Route
    data object Reading : Route
    data class ReadingPassage(val passageId: String) : Route
    data object Listening : Route
    /** Skill drills (SkillDrills.kt): whole-sentence listening, sentence writing, speed, guided conversation. */
    data object SentenceListening : Route
    data object SentenceWriting : Route
    data object SpeedDrill : Route
    data object GuidedDialogue : Route
    data object Writing : Route
    data object Pronunciation : Route
    data object Tones : Route
    data object Characters : Route
    /** Writing the Arabic or Urdu letters. */
    data object Letters : Route
    data object SpeakingPath : Route
    data object Phrasebook : Route
    data object Relax : Route
    data object Vocabulary : Route
    data object Library : Route
    data class Material(val materialId: String) : Route
    /** Cropping a photo just taken, before it is imported. */
    data object PhotoImport : Route
    data object Search : Route
    data object Plan : Route
    data object Progress : Route
    data class WordCheck(val language: LanguageCode) : Route
    data class Assessment(val language: LanguageCode? = null, val fromOnboarding: Boolean = false) : Route
    data class TutorDetail(val tutorId: String) : Route
    data class Conversation(val tutorId: String, val scenarioId: String? = null, val offline: Boolean = false) : Route
    data object Scenarios : Route
    /** Live speech-to-speech conversation (realtime API). */
    data class LiveVoice(val tutorId: String, val topic: String? = null) : Route
    data object Settings : Route
    data class SettingsPage(val section: SettingsSection) : Route
    data class ProviderDetail(val provider: ProviderId) : Route
    data object History : Route
    /** What happens to the learner's data, in plain words. */
    data object PrivacyNotice : Route
    /** The frequency word lists: levels, one level's words, one word, and a level test. */
    data object WordLevels : Route
    data class WordLevel(val level: Int) : Route
    data class WordDetail(val entryId: String) : Route
    data class WordTest(val level: Int) : Route

    companion object {
        fun encode(r: Route): String = when (r) {
            is TabRoot -> "tab|${r.tab}"
            is Courses -> "courses|${r.trackId.orEmpty()}"
            is LessonOverview -> "lesson|${r.lessonId}"
            is Practice -> "practice|${r.group}"
            is LessonPlayer -> "play|${r.lessonId}|${r.restart}"
            Review -> "review"; Mistakes -> "mistakes"; Grammar -> "grammar"; RetentionCheck -> "retention"
            is GrammarTopic -> "grammarTopic|${r.topicId}"
            Reading -> "reading"
            is ReadingPassage -> "passage|${r.passageId}"
            SentenceListening -> "sentListen"; SentenceWriting -> "sentWrite"; SpeedDrill -> "speed"; GuidedDialogue -> "guided"
            Listening -> "listening"; Writing -> "writing"; Pronunciation -> "pronunciation"; Tones -> "tones"; Characters -> "characters"; Letters -> "letters"; Relax -> "relax"
            SpeakingPath -> "speaking"; Phrasebook -> "phrasebook"
            Vocabulary -> "vocab"; Library -> "library"; PhotoImport -> "photo"
            is Material -> "material|${r.materialId}"
            Search -> "search"; Plan -> "plan"; Progress -> "progress"
            is WordCheck -> "wordCheck|${r.language.name}"
            is WeakSpot -> "weak|${r.topicKey}"
            is Assessment -> "assess|${r.language?.name.orEmpty()}|${r.fromOnboarding}"
            is TutorDetail -> "tutor|${r.tutorId}"
            is Conversation -> "conv|${r.tutorId}|${r.scenarioId.orEmpty()}|${r.offline}"
            is LiveVoice -> "live|${r.tutorId}|${r.topic.orEmpty()}"
            Scenarios -> "scenarios"; Settings -> "settings"
            is SettingsPage -> "settingsPage|${r.section}"
            is ProviderDetail -> "provider|${r.provider}"
            History -> "history"; PrivacyNotice -> "privacy"
            WordLevels -> "wordLevels"
            is WordLevel -> "wordLevel|${r.level}"
            is WordDetail -> "word|${r.entryId}"
            is WordTest -> "wordTest|${r.level}"
        }

        fun decode(s: String): Route? = runCatching {
            val p = s.split('|')
            fun arg(i: Int) = p.getOrElse(i) { "" }
            when (p[0]) {
                "tab" -> TabRoot(Tab.valueOf(arg(1)))
                "courses" -> Courses(arg(1).ifEmpty { null })
                "lesson" -> LessonOverview(arg(1))
                "practice" -> Practice(PracticeGroup.valueOf(arg(1)))
                "play" -> LessonPlayer(arg(1), arg(2) == "true")
                "review" -> Review; "mistakes" -> Mistakes; "grammar" -> Grammar; "retention" -> RetentionCheck
                "grammarTopic" -> GrammarTopic(arg(1))
                "reading" -> Reading
                "passage" -> ReadingPassage(arg(1))
                "sentListen" -> SentenceListening; "sentWrite" -> SentenceWriting; "speed" -> SpeedDrill; "guided" -> GuidedDialogue
                "listening" -> Listening; "writing" -> Writing; "pronunciation" -> Pronunciation; "tones" -> Tones; "characters" -> Characters; "letters" -> Letters; "relax" -> Relax
                "speaking" -> SpeakingPath; "phrasebook" -> Phrasebook
                "vocab" -> Vocabulary; "library" -> Library; "photo" -> PhotoImport
                "material" -> Material(arg(1))
                "search" -> Search; "plan" -> Plan; "progress" -> Progress
                "wordCheck" -> WordCheck(LanguageCode.valueOf(arg(1)))
                "weak" -> WeakSpot(arg(1))
                "assess" -> Assessment(arg(1).ifEmpty { null }?.let(LanguageCode::valueOf), arg(2) == "true")
                "tutor" -> TutorDetail(arg(1))
                "conv" -> Conversation(arg(1), arg(2).ifEmpty { null }, arg(3) == "true")
                "live" -> LiveVoice(arg(1), arg(2).ifEmpty { null })
                "scenarios" -> Scenarios; "settings" -> Settings
                "settingsPage" -> SettingsPage(SettingsSection.valueOf(arg(1)))
                "provider" -> ProviderDetail(ProviderId.valueOf(arg(1)))
                "history" -> History; "privacy" -> PrivacyNotice
                "wordLevels" -> WordLevels
                "wordLevel" -> WordLevel(arg(1).toInt())
                "word" -> WordDetail(arg(1))
                "wordTest" -> WordTest(arg(1).toInt())
                else -> null
            }
        }.getOrNull()
    }
}

/**
 * Where a notification or the home-screen widget opens the app (ADVISORY_BOARD REC-019): straight into the
 * due reviews or the next lesson, with the home screen underneath for Back.
 */
object DeepLink {
    const val EXTRA = "polyglot.open"
    const val REVIEW = "review"
    private const val LESSON = "lesson:"

    fun lesson(id: String) = LESSON + id

    /** Due reviews first, then the lesson to continue or start; null opens the home screen. */
    fun forStudy(dueReviews: Int, lessonId: String?): String? = when {
        dueReviews > 0 -> REVIEW
        lessonId != null -> lesson(lessonId)
        else -> null
    }

    fun stack(value: String?): List<Route>? {
        val home = Route.TabRoot(Tab.HOME)
        return when {
            value == REVIEW -> listOf(home, Route.Review)
            value != null && value.startsWith(LESSON) && value.length > LESSON.length -> listOf(home, Route.LessonPlayer(value.removePrefix(LESSON)))
            else -> null
        }
    }
}
