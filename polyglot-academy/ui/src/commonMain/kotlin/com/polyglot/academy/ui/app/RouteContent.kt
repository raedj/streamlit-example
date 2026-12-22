package com.polyglot.academy.ui.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.polyglot.academy.ui.feature.assessment.AssessmentScreen
import com.polyglot.academy.ui.feature.home.HomeScreen
import com.polyglot.academy.ui.feature.learn.CoursesScreen
import com.polyglot.academy.ui.feature.learn.LessonOverviewScreen
import com.polyglot.academy.ui.feature.lesson.LessonPlayerScreen
import com.polyglot.academy.ui.feature.me.HistoryScreen
import com.polyglot.academy.ui.feature.me.LibraryScreen
import com.polyglot.academy.ui.feature.me.MaterialScreen
import com.polyglot.academy.ui.feature.me.MeScreen
import com.polyglot.academy.ui.feature.me.SearchScreen
import com.polyglot.academy.ui.feature.me.VocabularyScreen
import com.polyglot.academy.ui.feature.plan.PlanScreen
import com.polyglot.academy.ui.feature.practice.GrammarListScreen
import com.polyglot.academy.ui.feature.practice.GrammarTopicScreen
import com.polyglot.academy.ui.feature.practice.ListeningScreen
import com.polyglot.academy.ui.feature.practice.MistakesScreen
import com.polyglot.academy.ui.feature.practice.PracticeScreen
import com.polyglot.academy.ui.feature.practice.PronunciationScreen
import com.polyglot.academy.ui.feature.practice.ReadingListScreen
import com.polyglot.academy.ui.feature.practice.ReadingPassageScreen
import com.polyglot.academy.ui.feature.practice.RelaxScreen
import com.polyglot.academy.ui.feature.practice.ReviewScreen
import com.polyglot.academy.ui.feature.practice.TonesScreen
import com.polyglot.academy.ui.feature.practice.WritingScreen
import com.polyglot.academy.ui.feature.progress.ProgressScreen
import com.polyglot.academy.ui.feature.settings.ProviderDetailScreen
import com.polyglot.academy.ui.feature.settings.SettingsHost
import com.polyglot.academy.ui.feature.tutor.ConversationScreen
import com.polyglot.academy.ui.feature.tutor.ScenariosScreen
import com.polyglot.academy.ui.feature.tutor.TutorDetailScreen
import com.polyglot.academy.ui.feature.tutor.TutorsScreen
import com.polyglot.academy.ui.navigation.Route
import com.polyglot.academy.ui.navigation.Tab

@Composable
fun RouteContent(route: Route) {
    // Counted only when the learner keeps the opt-in usage log (settings, your data); the screen's
    // type only, never what is on it. Tabs are counted by tab.
    val app = LocalApp.current
    LaunchedEffect(route) {
        app.services.usage.record("screen:" + ((route as? Route.TabRoot)?.tab?.name ?: route::class.simpleName ?: "Other"))
    }
    when (route) {
        is Route.TabRoot -> when (route.tab) {
            Tab.HOME -> HomeScreen()
            Tab.LEARN -> CoursesScreen(null, isTabRoot = true)
            Tab.PRACTICE -> PracticeScreen()
            Tab.TUTORS -> TutorsScreen()
            Tab.ME -> MeScreen()
        }
        is Route.Courses -> CoursesScreen(route.trackId, isTabRoot = false)
        is Route.LessonOverview -> LessonOverviewScreen(route.lessonId)
        is Route.LessonPlayer -> LessonPlayerScreen(route.lessonId, route.restart)
        is Route.Practice -> com.polyglot.academy.ui.feature.practice.PracticeGroupScreen(route.group)
        Route.Review -> ReviewScreen()
        Route.Mistakes -> MistakesScreen()
        Route.RetentionCheck -> com.polyglot.academy.ui.feature.practice.RetentionCheckScreen()
        is Route.WeakSpot -> com.polyglot.academy.ui.feature.practice.WeakSpotScreen(route.topicKey)
        Route.Grammar -> GrammarListScreen()
        is Route.GrammarTopic -> GrammarTopicScreen(route.topicId)
        Route.Reading -> ReadingListScreen()
        is Route.ReadingPassage -> ReadingPassageScreen(route.passageId)
        Route.Listening -> ListeningScreen()
        Route.SentenceListening -> com.polyglot.academy.ui.feature.practice.SentenceListeningScreen()
        Route.SentenceWriting -> com.polyglot.academy.ui.feature.practice.SentenceWritingScreen()
        Route.SpeedDrill -> com.polyglot.academy.ui.feature.practice.SpeedDrillScreen()
        Route.GuidedDialogue -> com.polyglot.academy.ui.feature.practice.GuidedDialogueScreen()
        Route.Writing -> WritingScreen()
        Route.Pronunciation -> PronunciationScreen()
        Route.Characters -> com.polyglot.academy.ui.feature.practice.CharactersScreen()
        Route.SpeakingPath -> com.polyglot.academy.ui.feature.practice.SpeakingPathScreen()
        Route.Phrasebook -> com.polyglot.academy.ui.feature.practice.PhrasebookScreen()
        Route.Tones -> TonesScreen()
        Route.Relax -> RelaxScreen()
        Route.Vocabulary -> VocabularyScreen()
        Route.Library -> LibraryScreen()
        is Route.Material -> MaterialScreen(route.materialId)
        Route.PhotoImport -> com.polyglot.academy.ui.feature.me.PhotoImportScreen()
        Route.Letters -> com.polyglot.academy.ui.feature.practice.LettersScreen()
        Route.PrivacyNotice -> com.polyglot.academy.ui.feature.settings.PrivacyNoticeScreen()
        Route.Search -> SearchScreen()
        Route.Plan -> PlanScreen()
        Route.Progress -> ProgressScreen()
        is Route.Assessment -> AssessmentScreen(route.language, route.fromOnboarding)
        is Route.WordCheck -> com.polyglot.academy.ui.feature.assessment.WordCheckScreen(route.language)
        is Route.TutorDetail -> TutorDetailScreen(route.tutorId)
        is Route.Conversation -> ConversationScreen(route.tutorId, route.scenarioId, route.offline)
        Route.Scenarios -> ScenariosScreen()
        is Route.LiveVoice -> com.polyglot.academy.ui.feature.tutor.LiveVoiceScreen(route.tutorId, route.topic)
        // One screen for both, so on a wide window the list keeps its place while the page beside it changes.
        Route.Settings, is Route.SettingsPage -> SettingsHost((route as? Route.SettingsPage)?.section)
        is Route.ProviderDetail -> ProviderDetailScreen(route.provider)
        Route.History -> HistoryScreen()
        Route.WordLevels -> com.polyglot.academy.ui.feature.practice.WordLevelsScreen()
        is Route.WordLevel -> com.polyglot.academy.ui.feature.practice.WordLevelScreen(route.level)
        is Route.WordDetail -> com.polyglot.academy.ui.feature.practice.WordDetailScreen(route.entryId)
        is Route.WordTest -> com.polyglot.academy.ui.feature.practice.WordTestScreen(route.level)
    }
}
