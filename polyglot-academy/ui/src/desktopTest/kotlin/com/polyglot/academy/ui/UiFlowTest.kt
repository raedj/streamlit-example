package com.polyglot.academy.ui

import kotlinx.coroutines.flow.flowOn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import com.polyglot.academy.core.model.LanguageCode
import com.polyglot.academy.core.model.ThemeMode
import com.polyglot.academy.ui.navigation.Route
import com.polyglot.academy.ui.navigation.SettingsSection
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import com.polyglot.academy.ui.navigation.Tab
import com.polyglot.academy.core.util.toLocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class UiFlowTest {
    // A screen that never becomes idle (an endless animation or loop) fails the test instead of hanging the build.
    @get:org.junit.Rule val timeout: org.junit.rules.Timeout = org.junit.rules.Timeout.seconds(180)

    private fun androidx.compose.ui.test.ComposeUiTest.waitForText(text: String, substring: Boolean = false, timeout: Long = 10_000) =
        waitUntil(timeoutMillis = timeout) { onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isNotEmpty() }

    @Test fun aNewInstallStartsInArabicAndCanSwitchToEnglish() = runDesktopComposeUiTest(800, 1700) {
        val app = TestApp()
        runBlocking { app.store.updateSettings { it.copy(accessibility = it.accessibility.copy(reducedMotion = true)) } }
        setContent { AppUnderTest(app) }
        waitForText("لنبدأ")
        // The language is chosen on the welcome screen itself (UX-09).
        onNodeWithText("English").performScrollTo().performClick()
        waitForText("Get started")
        assertEquals(LanguageCode.ENGLISH, runBlocking { app.store.currentProfile() }.interfaceLanguage)
    }

    @Test fun onboardingCanBeCompletedAndSavesChoices() = runDesktopComposeUiTest(800, 1700) {
        val app = TestApp()
        runBlocking {
            app.store.updateSettings { it.copy(accessibility = it.accessibility.copy(reducedMotion = true)) }
            app.store.updateProfile { it.copy(interfaceLanguage = LanguageCode.ENGLISH) }
        }
        setContent { AppUnderTest(app) }
        waitForText("Get started")
        onNodeWithText("Get started").performClick()
        waitForText("What is your native language?")
        onNodeWithText("Continue").performClick() // native: Arabic
        waitForText("Which language do you want to learn?")
        onNodeWithText("Spanish").performClick()
        onNodeWithText("Continue").performClick()
        waitForText("Preferred variety")
        onNodeWithText("Mexico").performClick()
        onNodeWithText("Continue").performClick()
        waitForText("Choose my level myself")
        onNodeWithText("Choose my level myself").performClick()
        onNodeWithText("A2 · Elementary — everyday situations").performScrollTo().performClick()
        onNodeWithText("Continue").performClick()
        waitForText("Why are you learning?")
        onNodeWithText("Travel").performClick()
        onNodeWithText("Continue").performClick()
        waitForText("How much time per day?")
        onNodeWithText("30 minutes a day").performClick()
        onNodeWithText("Continue").performClick()
        waitForText("How do you like to learn?")
        onNodeWithText("Skip for now").performClick()
        waitForText("Speaking practice")
        onNodeWithText("Continue").performClick()
        waitForText("Your privacy and AI")
        onNodeWithText("Continue").performClick()
        waitForText("A gentle daily reminder?")
        onNodeWithText("Continue").performClick()
        waitForText("Your plan")
        onNodeWithText("Starting level: A2 · Elementary — everyday situations").assertExists()
        onNodeWithText("Start learning").performClick()
        waitUntil(timeoutMillis = 10_000) { runBlocking { app.store.currentProfile().onboardingCompleted } }
        val p = runBlocking { app.store.currentProfile() }
        assertEquals(LanguageCode.SPANISH, p.activeLearningLanguage)
        assertEquals("es-mx", p.enrollment(LanguageCode.SPANISH)?.variantId)
        assertEquals(30, p.dailyMinutes)
        assertTrue("STYLE" in p.skippedOnboardingSteps)
        assertTrue(!runBlocking { app.store.currentSettings() }.privacy.cloudAiEnabled, "cloud AI must stay off by default")
        waitForText("Recommended next", substring = false).also { } // Home loads its plan & dashboard
    }

    @Test fun trialOnboardingAsksFiveQuestionsAndOffersOnlyItsThreeLanguages() = runDesktopComposeUiTest(800, 1700) {
        val app = TestApp(edition = com.polyglot.academy.core.service.AppEdition.TRIAL)
        runBlocking {
            app.store.updateSettings { it.copy(accessibility = it.accessibility.copy(reducedMotion = true)) }
            app.store.updateProfile { it.copy(interfaceLanguage = LanguageCode.ENGLISH) }
        }
        setContent { AppUnderTest(app) }
        waitForText("Short lessons, real conversations and smart reviews for learning English, Mandarin or Malay.")
        onNodeWithText("Get started").performClick()
        waitForText("Step 1 of 5") // the interface language was chosen on the welcome screen (UX-09)
        waitForText("Which language do you want to learn?")
        onNodeWithText("English").assertExists()
        onNodeWithText("Malay").assertExists()
        assertEquals(0, onAllNodesWithText("Spanish").fetchSemanticsNodes().size)
        onNodeWithText("· Preview", substring = true).assertExists() // Malay's mark, before the choice is made
        onNodeWithText("No language's content has been checked by a native speaker yet.", substring = true).assertExists()
        onNodeWithText("Mandarin Chinese").performClick()
        onNodeWithText("Continue").performClick()
        waitForText("Choose my level myself")
        onNodeWithText("Choose my level myself").performClick()
        onNodeWithText("Continue").performClick()
        waitForText("How much time per day?")
        onNodeWithText("Continue").performClick()
        waitForText("Your privacy and AI")
        onNodeWithText("Continue").performClick()
        waitForText("Your plan")
        onNodeWithText("Step 5 of 5").assertExists()
        onNodeWithText("Your first goal: one short lesson today. A longer estimate is under Learn.").assertExists()
        // The disclosure (REC-030) is in the title, and the whole of it is one tap away.
        assertTrue(onAllNodesWithText("What to expect: this course", substring = true).fetchSemanticsNodes().isEmpty())
        onNodeWithText("Written by AI, not checked by a native speaker", substring = true).performScrollTo().performClick()
        waitForText("What to expect: this course", substring = true)
        onNodeWithText("Start learning").performClick()
        waitUntil(timeoutMillis = 10_000) { runBlocking { app.store.currentProfile().onboardingCompleted } }
        val p = runBlocking { app.store.currentProfile() }
        assertEquals(LanguageCode.MANDARIN, p.activeLearningLanguage)
        assertEquals(LanguageCode.ARABIC, p.nativeLanguage)
        assertEquals(listOf(LanguageCode.MANDARIN), p.learningLanguages.map { it.language })
        waitForText("Recommended next", substring = false)
        onNode(hasText("Beginner", substring = true)).assertExists() // the level by name, not "self-selected"
        // The switcher on Home offers the same three languages.
        onNode(androidx.compose.ui.test.hasContentDescription("Switch language")).performClick()
        waitForText("Malay")
        onNodeWithText("English").assertExists()
        assertEquals(0, onAllNodesWithText("Spanish").fetchSemanticsNodes().size)
    }

    @Test fun newLearnerHomeShowsGuidanceInsteadOfStatistics() = runDesktopComposeUiTest(800, 1700) {
        val app = TestApp(); app.profile(level = null)
        setContent { AppUnderTest(app) }
        waitForText("Welcome! Let's find your starting point")
        onNodeWithText("Find your starting level").assertExists()
        assertTrue(onAllNodesWithText("This week").fetchSemanticsNodes().isEmpty(), "no charts for a learner without activity")
        assertTrue(onAllNodesWithText("Daily goal").fetchSemanticsNodes().isEmpty(), "no goals or counters at zero")
        assertTrue(onAllNodesWithText("Daily quests").fetchSemanticsNodes().isEmpty(), "no quests at zero")
    }

    @Test fun homeShowsOneProgressCardAfterTheFirstActivity() = runDesktopComposeUiTest(800, 1700) {
        val app = TestApp(); app.profile(); app.seedActivity()
        setContent { AppUnderTest(app) }
        waitForText("Daily goal")
        assertTrue(onAllNodesWithText("Welcome! Your first lesson is ready").fetchSemanticsNodes().isEmpty())
        assertEquals(1, onAllNodes(hasText("min today", substring = true)).fetchSemanticsNodes().size)
    }

    /** UX-02: on a 360×800 dp phone (the frame draws 2 px per dp) home is at most two screens long, and the quests' details wait in a sheet. */
    @Test fun homeIsAtMostTwoScreensLongOnAPhone() = runDesktopComposeUiTest(720, 1600) {
        val app = TestApp(); app.profile(); app.seedActivity()
        setContent { AppUnderTest(app) }
        waitForText("Daily goal", timeout = 30_000)
        waitForText("This week")
        val range = androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange
        val page = onAllNodes(androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(range)).fetchSemanticsNodes().maxBy { it.size.height }
        val hidden = page.config[range].maxValue()
        assertTrue(hidden <= page.size.height, "home is ${page.size.height + hidden} tall in a ${page.size.height} window")
        assertTrue(onAllNodesWithText("XP to the next rank", substring = true).fetchSemanticsNodes().isEmpty(), "points stay off the home screen")
        onNodeWithText("Daily quests").performScrollTo().performClick()
        waitForText("XP to the next rank", substring = true)
    }

    /** UX-10: progress and settings are in view without scrolling, and adding a language is confirmed first. */
    @Test fun myAccountShowsProgressAndSettingsAndConfirmsANewLanguage() = runDesktopComposeUiTest(720, 1600) {
        val app = TestApp(); app.profile(); app.seedActivity()
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.ME))) }
        waitForText("Lessons done")
        listOf(onNodeWithText("Lessons done").getUnclippedBoundsInRoot(), onNodeWithContentDescription("Settings").getUnclippedBoundsInRoot()).forEach {
            assertTrue(it.bottom <= androidx.compose.ui.unit.Dp(720f), "$it is under the tab bar")
        }
        onNodeWithText("Switch language").performClick()
        waitForText("Add a language")
        onNodeWithText("Malay").performScrollTo().performClick()
        waitForText("Add Malay?")
        assertEquals(LanguageCode.ENGLISH, runBlocking { app.store.currentProfile() }.activeLearningLanguage, "nothing changes before the answer")
        onNodeWithText("Cancel").performClick()
        onNodeWithText("Malay").performClick()
        waitForText("Add Malay?")
        onAllNodesWithText("Add a language").fetchSemanticsNodes().last().let { n -> onNode(androidx.compose.ui.test.SemanticsMatcher("confirm") { it.id == n.id }).performClick() }
        waitUntil(timeoutMillis = 10_000) { runBlocking { app.store.currentProfile() }.activeLearningLanguage == LanguageCode.MALAY }
        assertEquals(setOf(LanguageCode.ENGLISH, LanguageCode.MALAY), runBlocking { app.store.currentProfile() }.learningLanguages.map { it.language }.toSet())
    }

    /** UX-10: at text size 1.3 the level on My account stays on one line; the button moves under it. */
    @Test fun theLevelOnMyAccountStaysOnOneLineWithLargerText() = runDesktopComposeUiTest(360, 800) {
        val app = TestApp(); app.profile(); app.seedActivity()
        setContent {
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(1f, 1.3f)) {
                com.polyglot.academy.ui.app.PolyglotApp(app.services, com.polyglot.academy.ui.app.NoopPlatformUi, listOf(Route.TabRoot(Tab.ME)))
            }
        }
        waitForText("Lessons done")
        val layout = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        onNodeWithText("Beginner", substring = true, useUnmergedTree = true).fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult].action!!(layout)
        assertEquals(1, layout.first().lineCount)
    }

    @Test fun tutorsWithoutAiOfferScenesInsteadOfAnyTopic() = runDesktopComposeUiTest(800, 1700) {
        val app = TestApp(); app.profile()
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.TUTORS))) }
        waitForText("Practise a ready-made conversation")
        assertTrue(onAllNodesWithText("Talk about anything").fetchSemanticsNodes().isEmpty(), "no promise of any topic without AI")
        assertTrue(onAllNodesWithText("Topic (optional)").fetchSemanticsNodes().isEmpty())
        onNodeWithText("Choose a scene").performClick()
        waitForText("Ordering at a café", substring = true)
    }

    /** UX-11: at most seven cards on the tab (the reviews and six skills), and every exercise is one of them or one tap inside. */
    @Test fun practiceIsGroupedBySkill() = runDesktopComposeUiTest(800, 1700) {
        val app = TestApp(); app.profile()
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.PRACTICE))) }
        waitForText("Review what you learned")
        listOf("Words and phrases", "Listening", "Speaking", "Reading", "Writing", "Grammar and mistakes").forEach { onNodeWithText(it).assertExists() }
        listOf("Travel phrasebook", "Listen to sentences", "Guided conversation", "Write sentences", "Speed training").forEach {
            assertTrue(onAllNodesWithText(it).fetchSemanticsNodes().isEmpty(), "$it belongs inside its skill")
        }
        onNodeWithText("Listening").performClick()
        waitForText("Listen to sentences")
        onNodeWithText("Speed training").assertExists()
        assertTrue(onAllNodesWithText("Guided conversation").fetchSemanticsNodes().isEmpty())
    }

    /** UX-24: the unit being studied is first and open; the others are folded, finished ones last; one folded notice. */
    @Test fun learnOpensAtTheCurrentUnit() = runDesktopComposeUiTest(720, 1600) {
        val app = TestApp(); app.profile()
        val course = com.polyglot.academy.core.content.Curriculum.of(LanguageCode.ENGLISH)
        val units = course.units.filter { it.trackId == com.polyglot.academy.core.model.CourseUnit.GENERAL_TRACK }
        val finished = units.first { course.sequencer.orderedLessons().first().id in it.lessonIds }
        runBlocking { finished.lessonIds.forEach { app.services.study.completeLesson(course.lessonsById.getValue(it), 1.0) } }
        val next = runBlocking { course.sequencer.nextLesson(com.polyglot.academy.core.model.CefrLevel.A1, app.store.lessonProgress(LanguageCode.ENGLISH).first())!! }
        val current = units.first { next.id in it.lessonIds }
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.LEARN))) }
        waitForText("lessons practised", substring = true)
        val lesson = onAllNodesWithText(next.title.en).fetchSemanticsNodes()
        assertTrue(lesson.isNotEmpty() && lesson.first().boundsInRoot.bottom <= 1440f, "the next lesson is in view: ${lesson.map { it.boundsInRoot }}")
        val firstDone = course.lessonsById.getValue(finished.lessonIds.first()).title.en
        assertTrue(onAllNodesWithText(firstDone).fetchSemanticsNodes().isEmpty(), "a finished unit is folded")
        fun top(text: String) = onAllNodesWithText(text).fetchSemanticsNodes().first().positionInRoot.y
        assertTrue(top(current.title.en) < top(finished.title.en), "the current unit comes before the finished one")
        // That the course is AI-written and unchecked is said without opening the notice; the details are inside.
        val notice = onNodeWithText("Written by AI, not checked by a native speaker", substring = true)
        assertTrue(onAllNodesWithText("What to expect: this course", substring = true).fetchSemanticsNodes().isEmpty())
        notice.performClick()
        waitForText("What to expect: this course", substring = true)
    }

    /** Every practice exercise can still be reached, in every language, and the tab never lists more than seven cards. */
    @Test fun noPracticeExerciseIsLost() {
        LanguageCode.entries.forEach { lang ->
            val root = com.polyglot.academy.ui.feature.practice.practiceRoot(lang)
            assertTrue(root.size <= 7, "$lang has ${root.size} cards")
            val reachable = (root + com.polyglot.academy.ui.navigation.PracticeGroup.entries.flatMap { com.polyglot.academy.ui.feature.practice.practiceEntries(it, lang) }).map { it.route }.toSet()
            val wanted = listOf(Route.Review, Route.WordLevels, Route.Scenarios, Route.Reading, Route.SentenceListening, Route.GuidedDialogue, Route.SentenceWriting,
                Route.SpeedDrill, Route.SpeakingPath, Route.Phrasebook, Route.Mistakes, Route.Grammar, Route.Listening, Route.Writing, Route.Pronunciation, Route.Vocabulary) +
                (if (lang == LanguageCode.MANDARIN) listOf(Route.Tones, Route.Characters) else emptyList()) +
                (if (com.polyglot.academy.core.arabic.ArabicLetters.supports(lang)) listOf(Route.Letters) else emptyList())
            assertEquals(emptyList(), wanted.filter { it !in reachable }, "$lang")
        }
        com.polyglot.academy.ui.navigation.PracticeGroup.entries.forEach { assertEquals(Route.Practice(it), Route.decode(Route.encode(Route.Practice(it)))) }
    }

    @Test fun sentenceWritingStartsARound() = runDesktopComposeUiTest(800, 1700) {
        val app = TestApp(); app.profile()
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.PRACTICE), Route.SentenceWriting)) }
        waitForText("Start")
        onNodeWithText("Start").performScrollTo().performClick()
        waitForText("Compare with the model")
    }

    @Test fun guidedConversationAcceptsTheModelAnswer() = runDesktopComposeUiTest(800, 1700) {
        val app = TestApp(); app.profile()
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.PRACTICE), Route.GuidedDialogue)) }
        waitForText("Choose a situation")
        // Explanations are in Arabic for this learner, so the situations are listed by their Arabic titles.
        val first = com.polyglot.academy.core.content.Curriculum.of(LanguageCode.ENGLISH).scenarios.minBy { it.level.ordinal }
        onNodeWithText(first.title.ar).performScrollTo().performClick()
        waitForText("Or type your answer")
        onNode(hasSetTextAction()).performTextInput(first.beats.first().modelAnswer)
        onNodeWithText("Check").performScrollTo().performClick()
        waitForText("Understood", substring = true)
    }

    /** UX-09: a screen reader hears which interface language is chosen. */
    @Test fun theWelcomeScreenSaysWhichLanguageIsSelected() = runDesktopComposeUiTest(720, 1600) {
        val app = TestApp()
        runBlocking { app.store.updateProfile { it.copy(interfaceLanguage = LanguageCode.ENGLISH) } }
        setContent { AppUnderTest(app) }
        waitForText("Get started")
        onNodeWithText("English").assertIsSelected()
        onNodeWithText("العربية").assertIsNotSelected()
        onNodeWithText("العربية").performScrollTo().performClick()
        waitForText("لنبدأ")
        onNodeWithText("العربية").assertIsSelected()
    }

    private class NotificationUi(var grant: Boolean) : com.polyglot.academy.ui.app.PlatformUi by com.polyglot.academy.ui.app.NoopPlatformUi {
        var asked = 0; var settingsOpened = 0
        override suspend fun requestNotificationPermission(): Boolean { asked++; return grant }
        override fun openAppSettings() { settingsOpened++ }
    }

    /** UX-15: only turning the reminder on asks for the permission; a new day or time does not. */
    @Test fun changingTheReminderNeverAsksForPermissionAgain() = runDesktopComposeUiTest(720, 1600) {
        val app = TestApp(); app.profile(); val ui = NotificationUi(grant = true)
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.ME), Route.SettingsPage(SettingsSection.REMINDERS)), ui) }
        waitForText("Daily reminder")
        onNodeWithText("Daily reminder").performClick()
        waitForText("Days")
        assertEquals(1, ui.asked)
        onNodeWithText("Mon").performScrollTo().performClick()
        waitUntil(timeoutMillis = 5_000) { runBlocking { app.store.currentSettings() }.reminders.days.size == 6 }
        assertEquals(1, ui.asked, "a day asks for nothing")
        onNodeWithText("Time").performScrollTo().performClick()
        waitForText("Save")
        onNodeWithText("19").performTextReplacement("08")
        onNodeWithText("Save").performClick()
        waitUntil(timeoutMillis = 5_000) { runBlocking { app.store.currentSettings() }.reminders.hour == 8 }
        assertEquals(1, ui.asked, "a time asks for nothing")
    }

    /** NEW-08: a refused permission leaves the reminder off, says why, and offers the phone's settings; trying again works. */
    @Test fun aRefusedReminderStaysOffAndCanBeTurnedOnLater() = runDesktopComposeUiTest(720, 1600) {
        val app = TestApp(); app.profile(); val ui = NotificationUi(grant = false)
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.ME), Route.SettingsPage(SettingsSection.REMINDERS)), ui) }
        waitForText("Daily reminder")
        onNodeWithText("Daily reminder").performClick()
        waitForText("Check that notifications are allowed", substring = true)
        assertTrue(!runBlocking { app.store.currentSettings() }.reminders.enabled, "a reminder that cannot be shown is not on")
        onNodeWithText("Open the phone's settings").performClick()
        assertEquals(1, ui.settingsOpened)
        ui.grant = true
        onNodeWithText("Daily reminder").performClick()
        waitUntil(timeoutMillis = 5_000) { runBlocking { app.store.currentSettings() }.reminders.enabled }
        waitForText("Days")
        assertTrue(onAllNodesWithText("Check that notifications are allowed", substring = true).fetchSemanticsNodes().isEmpty())
    }

    /** UX-15: help can be searched, and its report is copied, not sent. */
    @Test fun helpIsSearchedAndCopiesAReport() = runDesktopComposeUiTest(720, 1600) {
        val app = TestApp(); app.profile()
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.ME), Route.SettingsPage(SettingsSection.HELP))) }
        waitForText("The microphone doesn't work.")
        onNode(hasSetTextAction()).performTextInput("sleep")
        waitForText("Can I learn while I sleep?")
        assertTrue(onAllNodesWithText("The microphone doesn't work.").fetchSemanticsNodes().isEmpty())
        onNodeWithText("Copy the details").performScrollTo().performClick()
        waitForText("Copied. Paste it into your message", substring = true)
    }

    @Test fun settingsKeepKeysAndModelsUnderAdvanced() = runDesktopComposeUiTest(800, 1700) {
        val app = TestApp(); app.profile()
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.ME), Route.Settings)) }
        waitForText("Advanced")
        assertTrue(onAllNodesWithText("AI providers").fetchSemanticsNodes().isEmpty())
        fun state() = onNodeWithText("Advanced").fetchSemanticsNode().config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.StateDescription)
        assertEquals("Closed", state())
        onNodeWithText("Advanced").performClick()
        waitForText("AI providers")
        assertEquals("Open", state())
        onNodeWithText("Voice services").assertExists()
        onNodeWithText("On-device models").assertExists()
    }

    private fun tabLabelsFitAtDoubleText(ui: LanguageCode, labels: List<String>) = runDesktopComposeUiTest(720, 1600) {
        val app = TestApp(); app.profile(ui = ui)
        setContent {
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(2f, 2f)) {
                com.polyglot.academy.ui.app.PolyglotApp(app.services, com.polyglot.academy.ui.app.NoopPlatformUi, listOf(Route.TabRoot(Tab.PRACTICE)))
            }
        }
        labels.forEach { label ->
            waitForText(label)
            // The tab bar is drawn last, so its label is the last node with this text.
            val node = onAllNodesWithText(label).fetchSemanticsNodes().last()
            val layout = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
            node.config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult].action!!(layout)
            val r = layout.first()
            val natural = r.multiParagraph.intrinsics.maxIntrinsicWidth
            assertTrue(natural <= r.layoutInput.constraints.maxWidth, "$label needs $natural but has ${r.layoutInput.constraints.maxWidth}")
        }
    }

    @Test fun tabLabelsFitAtDoubleTextInEnglish() = tabLabelsFitAtDoubleText(LanguageCode.ENGLISH, listOf("Home", "Learn", "Practice", "Tutors", "Me"))

    @Test fun tabLabelsFitAtDoubleTextInArabic() = tabLabelsFitAtDoubleText(LanguageCode.ARABIC, listOf("الرئيسية", "تعلّم", "تدرّب", "المعلّمون", "حسابي"))

    @Test fun reviewAsksForTheWordAndChecksTheAnswer() = runDesktopComposeUiTest(800, 1700) {
        val app = TestApp(); app.profile()
        runBlocking { app.services.study.introduceVocabulary(LanguageCode.ENGLISH, listOf("en_hello")) }
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.PRACTICE), Route.Review)) }
        waitForText("How do you say this?")
        onNodeWithText("مرحبًا").assertExists()
        assertTrue(onAllNodesWithText("hello").fetchSemanticsNodes().isEmpty(), "the word stays hidden until answered")
        onNode(hasSetTextAction()).performTextInput("helo")
        onNodeWithText("Check").performClick()
        waitForText("Almost there")
        onNodeWithText("Continue").performClick()
        waitUntil(timeoutMillis = 5_000) { runBlocking { app.store.states(LanguageCode.ENGLISH).first().single().totalReviews == 1 } }
    }

    @Test fun anotherKeyboardIsToldToSwitchAndNotMarkedWrong() = runDesktopComposeUiTest(800, 1700) {
        val app = TestApp(); app.profile()
        runBlocking { app.services.study.introduceVocabulary(LanguageCode.ENGLISH, listOf("en_hello")) }
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.PRACTICE), Route.Review)) }
        waitForText("How do you say this?")
        onNode(hasSetTextAction()).performTextInput("مرحبا")
        onNodeWithText("Check").performClick()
        waitForText("Your keyboard seems to be in another language", substring = true)
        assertTrue(onAllNodesWithText("Not quite").fetchSemanticsNodes().isEmpty())
        assertEquals(0, runBlocking { app.store.states(LanguageCode.ENGLISH).first().single().totalReviews })
    }

    private fun androidx.compose.ui.test.ComposeUiTest.assertPinned(text: String) {
        var node: androidx.compose.ui.semantics.SemanticsNode? = onNodeWithText(text).fetchSemanticsNode()
        while (node != null) {
            assertTrue(androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange !in node.config, "$text scrolls with the card")
            node = node.parent
        }
    }

    private fun androidx.compose.ui.test.ComposeUiTest.reviewOnASmallPhone(app: TestApp, fontScale: Float) = setContent {
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(1f, fontScale)) {
            com.polyglot.academy.ui.app.PolyglotApp(app.services, com.polyglot.academy.ui.app.NoopPlatformUi, listOf(Route.TabRoot(Tab.PRACTICE), Route.Review))
        }
    }

    /** UX-12: a saved phrase is rated by the learner; at double text on 360 dp no rating word is broken and all four are on screen. */
    @Test fun theFourRatingsFitASmallPhoneAtDoubleText() = runDesktopComposeUiTest(360, 640) {
        val app = TestApp(); app.profile()
        runBlocking {
            app.store.savePhrase(com.polyglot.academy.core.model.SavedPhrase("phrase_1", LanguageCode.ENGLISH, "See you later", "أراك لاحقًا", null, null, TEST_NOW))
            app.services.reviews.addToReview(LanguageCode.ENGLISH, "phrase_1")
        }
        reviewOnASmallPhone(app, 2f)
        waitForText("Show answer")
        onNodeWithText("Show answer").performClick()
        waitForText("Again")
        listOf("Again", "Hard", "Good", "Easy").forEach { label ->
            val node = onNodeWithText(label, useUnmergedTree = true).fetchSemanticsNode()
            val layout = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
            node.config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult].action!!(layout)
            val needs = layout.first().multiParagraph.intrinsics.maxIntrinsicWidth
            assertTrue(needs <= layout.first().layoutInput.constraints.maxWidth, "$label needs $needs but has ${layout.first().layoutInput.constraints.maxWidth}")
            val box = onNodeWithText(label, useUnmergedTree = true).getUnclippedBoundsInRoot()
            assertTrue(box.bottom <= androidx.compose.ui.unit.Dp(640f), "$label at $box")
        }
        onNodeWithText("Good").performClick()
        waitForText("Session complete")
    }

    /** UX-12: the answer's buttons are pinned, and the rarer actions wait in the menu. */
    @Test fun theReviewKeepsItsActionsPinnedAndTheRestInTheMenu() = runDesktopComposeUiTest(360, 640) {
        val app = TestApp(); app.profile()
        runBlocking { app.services.study.introduceVocabulary(LanguageCode.ENGLISH, listOf("en_hello", "en_goodbye")) }
        reviewOnASmallPhone(app, 1.3f)
        waitForText("How do you say this?")
        assertPinned("Check"); assertPinned("I don't remember")
        assertTrue(onAllNodesWithText("Remove from reviews").fetchSemanticsNodes().isEmpty(), "removing is not one tap away")
        onNodeWithText("1/2").assertExists()
        onNodeWithText("I don't remember").performClick()
        waitForText("Here it is")
        assertPinned("Here it is"); assertPinned("Continue")
        onNodeWithText("Continue").performClick()
        waitForText("2/3") // a forgotten card comes back at the end of the session
        onNodeWithContentDescription("More options for this card").performClick()
        onNodeWithText("Remove from reviews").performClick()
        waitForText("Remove this item from your reviews?")
        onNodeWithText("Cancel").performClick()
        onNodeWithContentDescription("More options for this card").performClick()
        onNodeWithText("Later: tomorrow").performClick()
        waitForText("3/3")
    }

    @Test fun lessonRecallCanBeBuiltFromTiles() = runDesktopComposeUiTest(800, 1700) {
        val app = TestApp(); app.profile()
        val lesson = com.polyglot.academy.core.content.Curriculum.of(LanguageCode.ENGLISH).lessonsById.getValue("en_l_greetings")
        val index = lesson.exercises.indexOfFirst { it.id.contains(com.polyglot.academy.core.model.WORD_RECALL_MARK) }
        runBlocking { app.services.study.saveResumePoint(lesson, index) }
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.HOME), Route.LessonPlayer("en_l_greetings"))) }
        waitForText("Build it by tapping")
        onNodeWithText("Build it by tapping").performClick()
        "hello".forEach { letter -> onNodeWithText(letter.toString()).performClick() }
        onNodeWithText("Check").performClick()
        waitForText("Correct!")
    }

    /** UX-06: the lesson bar follows the real status-bar inset (none on desktop), not a fixed 24dp band. */
    @Test fun theLessonCloseButtonSitsAtTheTopWithoutAFixedBand() = runDesktopComposeUiTest(800, 1700) {
        val app = TestApp(); app.profile()
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.HOME), Route.LessonPlayer("en_l_greetings"))) }
        waitUntil(timeoutMillis = 10_000) { onAllNodes(androidx.compose.ui.test.hasContentDescription("Close")).fetchSemanticsNodes().isNotEmpty() }
        val top = onAllNodes(androidx.compose.ui.test.hasContentDescription("Close"))[0].getUnclippedBoundsInRoot().top
        assertTrue(top < androidx.compose.ui.unit.Dp(20f), "close button top = $top")
    }

    @Test fun theHomeSuggestionOpensTheLessonItselfInOneTap() = runDesktopComposeUiTest(800, 1700) {
        val app = TestApp(); app.profile()
        val lesson = com.polyglot.academy.core.content.Curriculum.of(LanguageCode.ENGLISH).lessonsById.getValue("en_l_greetings")
        val index = lesson.exercises.indexOfFirst { it.id.contains(com.polyglot.academy.core.model.WORD_RECALL_MARK) }
        runBlocking { app.services.study.saveResumePoint(lesson, index) }
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.HOME))) }
        waitForText("Continue ·", substring = true, timeout = 30_000)
        onNodeWithText("Continue ·", substring = true).performClick()
        // The exercise itself, not the lesson overview in between (ADVISORY_BOARD REC-019).
        waitForText("Build it by tapping")
        assertTrue(onAllNodesWithText("Start lesson").fetchSemanticsNodes().isEmpty())
    }

    @Test fun theGrammarRuleComesRightBeforeTheExercisesThatUseIt() = runDesktopComposeUiTest(800, 1700) {
        val app = TestApp(); app.profile()
        val lesson = com.polyglot.academy.core.content.Curriculum.of(LanguageCode.ENGLISH).lessonsById.getValue("en_l_greetings")
        val index = lesson.exercises.indexOfFirst { it is com.polyglot.academy.core.model.Exercise.GrammarNote }
        assertTrue(lesson.exercises[index + 1] is com.polyglot.academy.core.model.Exercise.FillInBlank)
        runBlocking { app.services.study.saveResumePoint(lesson, index) }
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.HOME), Route.LessonPlayer("en_l_greetings"))) }
        waitForText("to be", substring = true)
        onNodeWithText("Continue").performClick()
        waitForText("My name _____ Sara.")
        assertTrue(runBlocking { app.store.attempts(LanguageCode.ENGLISH).first() }.isEmpty())
    }

    @Test fun theProvidersPageShowsTodaysCloudUseAndSetsADailyLimit() = runDesktopComposeUiTest(800, 1700) {
        val app = TestApp(); app.profile()
        val today = TEST_NOW.toLocalDate().toString()
        runBlocking {
            app.store.updateSettings { st ->
                st.copy(cloudBudget = com.polyglot.academy.core.ai.CloudBudget(dailyTokenLimit = 20_000))
            }
            app.store.updateCloudDay(today, 31) { com.polyglot.academy.core.ai.CloudDay(tokens = 17_000, requests = 12) }
        }
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.ME), Route.SettingsPage(com.polyglot.academy.ui.navigation.SettingsSection.PROVIDERS))) }
        waitForText("Today: 17,000 tokens in 12 requests", substring = true, timeout = 30_000)
        onNodeWithText("85% of today's text limit is used.").assertExists()
        onNodeWithText("50,000").performScrollTo().performClick()
        waitUntil(timeoutMillis = 10_000) { runBlocking { app.store.currentSettings().cloudBudget.dailyTokenLimit } == 50_000L }
    }

    @Test fun repeatedMistakesOnOneGrammarPointLeadToAShortSessionOnIt() = runDesktopComposeUiTest(800, 1700) {
        val app = TestApp(); app.profile(); app.seedActivity()
        val en = LanguageCode.ENGLISH
        val lesson = com.polyglot.academy.core.content.Curriculum.of(en).lessons
            .first { l -> l.grammarTopicId != null && l.exercises.count(com.polyglot.academy.core.learning.Weakness::practisesGrammar) >= 3 }
        runBlocking {
            lesson.exercises.filter(com.polyglot.academy.core.learning.Weakness::practisesGrammar).take(3).forEach { e ->
                app.services.study.recordExercise(en, lesson.id, e, com.polyglot.academy.core.service.ExerciseOutcome(false, 0.0, "x"), "wrong", 1_000, 0, "p")
            }
        }
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.HOME))) }
        waitForText("A point to practise:", substring = true, timeout = 30_000)
        onNodeWithText("Practise it now").performScrollTo().performClick()
        waitForText("Exercise 1 of", substring = true)
        onNodeWithText("Read the rule first").assertExists()
    }

    @Test fun theTrialButtonSavesANoteAboutThisScreenAndSettingsCopiesIt() = runDesktopComposeUiTest(800, 1700) {
        val app = TestApp(edition = com.polyglot.academy.core.service.AppEdition.TRIAL); app.profile()
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.ME), Route.Progress)) }
        waitUntil(timeoutMillis = 10_000) { onAllNodesWithContentDescription("There's a problem here").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithContentDescription("There's a problem here").performClick()
        waitForText("What went wrong?")
        onNodeWithText("What went wrong?").performTextInput("the chart overlaps the title")
        onNodeWithText("Save").performClick()
        waitForText("Notes so far: 1", substring = true)
        val notes = app.services.platform.trialNotes()!!
        assertTrue("screen: TabRoot(tab=ME) > Progress" in notes, notes)
        assertTrue("note: the chart overlaps the title" in notes, notes)
        assertTrue("dp, LTR, light" in notes, notes)
    }

    @Test fun theFullEditionHasNoTrialButton() = runDesktopComposeUiTest(800, 1700) {
        val app = TestApp(); app.profile()
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.ME), Route.SettingsPage(SettingsSection.ABOUT))) }
        waitForText("Open-source licences")
        onAllNodesWithContentDescription("There's a problem here").assertCountEquals(0)
    }

    @Test fun theLicencesPageOpensFromAboutAndShowsAFullText() = runDesktopComposeUiTest(800, 1700) {
        val app = TestApp(); app.profile()
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.ME), Route.SettingsPage(SettingsSection.ABOUT))) }
        waitForText("Open-source licences")
        onNodeWithText("Open-source licences").performScrollTo().performClick()
        waitForText("Leptonica")
        onNodeWithText("Leptonica").performScrollTo().performClick()
        waitForText("Copyright (C) 2001-2020 Leptonica", substring = true)
    }

    @Test fun theProgressPageNamesTheWeakestTopicAndOpensItsPractice() = runDesktopComposeUiTest(800, 1700) {
        // No seeded activity, so the topic's six answers are the only ones.
        val app = TestApp(); app.profile()
        val en = LanguageCode.ENGLISH
        val lesson = com.polyglot.academy.core.content.Curriculum.of(en).lessons
            .first { l -> l.grammarTopicId != null && l.exercises.count(com.polyglot.academy.core.learning.Weakness::practisesGrammar) >= 3 }
        val title = com.polyglot.academy.core.content.Curriculum.of(en).grammarById.getValue(lesson.grammarTopicId!!).title.en
        runBlocking {
            lesson.exercises.filter(com.polyglot.academy.core.learning.Weakness::practisesGrammar).take(3).forEach { e ->
                repeat(2) { app.services.study.recordExercise(en, lesson.id, e, com.polyglot.academy.core.service.ExerciseOutcome(false, 0.0, "x"), "wrong", 1_000, 0, "p") }
            }
        }
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.ME), Route.Progress)) }
        waitForText("Strengths and weak points", timeout = 30_000)
        onNodeWithText("Needs work").assertExists()
        onNodeWithText("$title: 0% (0 of 6)").assertExists()
        onNodeWithText("Practise: $title").performScrollTo().performClick()
        waitForText("Exercise 1 of", substring = true)
    }

    @Test fun theProgressPageMarksAnICanStatementOnlyAfterItsExercisesAreRight() = runDesktopComposeUiTest(800, 2400) {
        val app = TestApp(); app.profile()
        val en = LanguageCode.ENGLISH
        val c = com.polyglot.academy.core.content.Curriculum.of(en)
        val st = com.polyglot.academy.core.assessment.CanDo.status(c, emptyList(), emptyList()).first()
        val ids = com.polyglot.academy.core.assessment.CanDo.evidence(c, st.skill, st.level)
        val lessonOf = c.lessons.flatMap { l -> l.exercises.map { it.id to (l to it) } }.toMap()
        runBlocking {
            ids.forEach { id -> val (l, e) = lessonOf.getValue(id)
                app.services.study.recordExercise(en, l.id, e, com.polyglot.academy.core.service.ExerciseOutcome(true, 1.0, "ok"), "ok", 1_000, 0, "p") }
        }
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.ME), Route.Progress)) }
        waitForText("What you can do", timeout = 30_000)
        onNodeWithText("not a certificate", substring = true).assertExists()
        onNodeWithText("✓ ${st.level.label} · ${st.text.en}").performScrollTo().assertExists()
        // No mission was passed, so the first speaking statement is still "next".
        onNodeWithText("Next · A1 · ${com.polyglot.academy.core.speaking.SpeakingPath.missions.first().canDo.en}").performScrollTo().assertExists()
    }

    @Test fun fromA2TheInstructionIsInTheLanguageBeingLearnedWithItsTranslationOneTapAway() = runDesktopComposeUiTest(800, 1700) {
        val app = TestApp(); app.profile()
        val en = com.polyglot.academy.core.content.Curriculum.of(LanguageCode.ENGLISH)
        val lesson = en.lessons.first { l -> l.level == com.polyglot.academy.core.model.CefrLevel.A2 && l.exercises.first() is com.polyglot.academy.core.model.Exercise.Flashcard }
        val instruction = lesson.exercises.first().instruction
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.HOME), Route.LessonPlayer(lesson.id, restart = true))) }
        waitForText(instruction.en)
        assertTrue(onAllNodesWithText(instruction.ar).fetchSemanticsNodes().isEmpty(), "the explanation language waits for a tap")
        onNodeWithText("Show translation").performClick()
        waitForText(instruction.ar)
        // Turned off, the instruction is in the explanation language again.
        runBlocking { app.store.updateProfile { it.copy(immersion = false) } }
        waitUntil(timeoutMillis = 10_000) { onAllNodesWithText("Show translation").fetchSemanticsNodes().isEmpty() }
    }

    @Test fun aWeeklyRetentionCheckIsMeasuredAndShownBesideTheEstimate() = runDesktopComposeUiTest(800, 1700) {
        val app = TestApp(); app.profile(); app.seedActivity()
        val en = LanguageCode.ENGLISH
        // Six words learned ten days ago and not reviewed since.
        runBlocking {
            app.clock.current = TEST_NOW - 10 * 86_400_000L
            val seeded = app.store.states(en).first().map { it.itemId }.toSet()
            val ids = com.polyglot.academy.core.content.Curriculum.of(en).vocabularyById.keys.filter { it !in seeded }.take(6)
            ids.forEach { app.services.reviews.addToReview(en, it) }
            app.services.reviews.cards(en, app.store.states(en).first().filter { it.itemId in ids })
                .forEach { app.services.reviews.rate(it, com.polyglot.academy.core.model.RecallRating.GOOD, 1_000) }
            app.clock.current = TEST_NOW
        }
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.ME), Route.Progress)) }
        waitForText("What you actually remembered", timeout = 30_000)
        onNodeWithText("No check taken yet.").assertExists()
        onNodeWithText("Start the check").performScrollTo().performClick()
        repeat(5) { i ->
            waitForText("Word ${i + 1} of 5")
            onNodeWithText("I don't remember").performClick()
            waitForText("Here it is")
            onNodeWithText("Continue").performClick()
        }
        waitForText("You remembered 0 of 5")
        val checks = runBlocking { app.store.currentProfile().retentionChecks }
        assertEquals(5, checks.size)
        assertTrue(checks.none { it.correct } && checks.all { it.ageDays == 10 })
        onNodeWithText("Back to progress").performClick()
        waitForText("Learned 1–4 weeks ago: 0 of 5 remembered (0%)", substring = true)
        waitForText("Next check from", substring = true)
    }

    @Test fun theWordCheckIsSavedApartFromPlacement() = runDesktopComposeUiTest(800, 1700) {
        val app = TestApp(); app.profile()
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.ME), Route.WordCheck(LanguageCode.ENGLISH))) }
        waitForText("Take the word check", timeout = 30_000)
        onNodeWithText("Take the word check").performClick()
        repeat(com.polyglot.academy.core.assessment.WordCheck.SIZE) { i ->
            waitForText("Word ${i + 1} of ${com.polyglot.academy.core.assessment.WordCheck.SIZE}")
            onNodeWithText("I don't know it").performClick()
        }
        waitForText("You recalled 0 of 20 words.")
        val results = runBlocking { app.store.assessments(LanguageCode.ENGLISH).first() }
        assertEquals(com.polyglot.academy.core.model.AssessmentKind.PROGRESS_CHECK, results.single().kind)
    }

    @Test fun thePlacementTestMovesOnAndShowsTheSentenceWithTheBlank() = runDesktopComposeUiTest(800, 1700) {
        val app = TestApp(); app.profile()
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.ME), Route.Assessment(LanguageCode.MANDARIN))) }
        waitForText("Start test", timeout = 30_000)
        onNodeWithText("Start test").performClick()
        waitForText("Question 1 · up to 14")
        // Every A1 question for Mandarin is a sentence with a blank; it must be on screen, not only its instruction.
        assertTrue(onAllNodesWithText("___", substring = true).fetchSemanticsNodes().isNotEmpty(), "the sentence with the blank is shown")
        onNodeWithText("I don't know").performClick()
        waitForText("Question 2 · up to 14")
    }

    @Test fun aNewWordIsShownAndEarnsNoScore() = runDesktopComposeUiTest(800, 1700) {
        val app = TestApp(); app.profile()
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.HOME), Route.LessonPlayer("en_l_greetings", restart = true))) }
        val total = com.polyglot.academy.core.content.Curriculum.of(LanguageCode.ENGLISH).lessonsById.getValue("en_l_greetings").exercises.size
        waitForText("1/$total")
        onNodeWithText("مرحبًا").assertExists() // the meaning is there from the start
        onNodeWithText("Continue").performClick()
        waitForText("2/$total")
        assertTrue(runBlocking { app.store.attempts(LanguageCode.ENGLISH).first() }.isEmpty())
    }

    @Test fun aPassedLessonSaysPractisedNotMastered() = runDesktopComposeUiTest(800, 1700) {
        val app = TestApp(); app.profile()
        val lesson = com.polyglot.academy.core.content.Curriculum.of(LanguageCode.ENGLISH).lessonsById.getValue("en_l_greetings")
        runBlocking { app.services.study.completeLesson(lesson, 0.9) }
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.LEARN))) }
        waitForText("lessons practised", substring = true)
        onAllNodesWithText("Practised", substring = true).fetchSemanticsNodes().let { assertTrue(it.isNotEmpty()) }
        assertTrue(onAllNodesWithText("astered", substring = true).fetchSemanticsNodes().isEmpty())
    }

    @Test fun wrongFillInBlankShowsCorrectAnswerAndRecordsMistake() = runDesktopComposeUiTest(800, 1700) {
        val app = TestApp(); app.profile()
        val lesson = com.polyglot.academy.core.content.Curriculum.of(LanguageCode.ENGLISH).lessonsById.getValue("en_l_greetings")
        val idx = lesson.exercises.indexOfFirst { it is com.polyglot.academy.core.model.Exercise.FillInBlank }
        runBlocking { app.services.study.saveResumePoint(lesson, idx) }
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.HOME), Route.LessonPlayer(lesson.id))) }
        waitUntil(timeoutMillis = 10_000) { onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
        onNode(hasSetTextAction()).performTextInput("are")
        onNodeWithText("Check").performClick()
        waitForText("Not quite")
        onNodeWithText("Answer: is").assertExists()
        waitUntil(timeoutMillis = 5_000) { runBlocking { app.store.mistakes(LanguageCode.ENGLISH).first().isNotEmpty() } }
    }

    @Test fun enterChecksATypedAnswerAndThenGoesOn() = runDesktopComposeUiTest(800, 1700) {
        val app = TestApp(); app.profile()
        val lesson = com.polyglot.academy.core.content.Curriculum.of(LanguageCode.ENGLISH).lessonsById.getValue("en_l_greetings")
        val idx = lesson.exercises.indexOfFirst { it is com.polyglot.academy.core.model.Exercise.FillInBlank }
        runBlocking { app.services.study.saveResumePoint(lesson, idx) }
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.HOME), Route.LessonPlayer(lesson.id))) }
        waitUntil(timeoutMillis = 10_000) { onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
        onNode(hasSetTextAction()).performTextInput("are")
        onNode(hasSetTextAction()).performKeyInput { pressKey(androidx.compose.ui.input.key.Key.Enter) }
        waitForText("Not quite")
        // The verdict takes the focus, so the next Enter continues to the next exercise.
        onNodeWithText("Not quite").performKeyInput { pressKey(androidx.compose.ui.input.key.Key.Enter) }
        waitForText("${idx + 2}/${lesson.exercises.size}")
    }

    /** A lesson ending in a typed gap, answered wrongly, on a small phone with large text (360×640 dp, text ×1.3). */
    private fun androidx.compose.ui.test.ComposeUiTest.wrongLastGapOnASmallPhone(): com.polyglot.academy.core.model.Lesson {
        val app = TestApp(); app.profile()
        val lesson = com.polyglot.academy.core.content.Curriculum.of(LanguageCode.ENGLISH).lessons
            .first { it.exercises.last() is com.polyglot.academy.core.model.Exercise.FillInBlank }
        runBlocking { app.services.study.saveResumePoint(lesson, lesson.exercises.lastIndex) }
        setContent {
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(1f, 1.3f)) {
                com.polyglot.academy.ui.app.PolyglotApp(app.services, com.polyglot.academy.ui.app.NoopPlatformUi, listOf(Route.TabRoot(Tab.HOME), Route.LessonPlayer(lesson.id)))
            }
        }
        waitUntil(timeoutMillis = 10_000) { onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
        onNode(hasSetTextAction()).performTextInput("zzqx")
        onNodeWithText("Check").performClick()
        waitForText("Not quite")
        return lesson
    }

    /** UX-04: on a phone the verdict is pinned with its buttons, not placed in the scrolling exercise below the fold. */
    @Test fun onASmallPhoneTheVerdictIsInViewWithoutScrolling() = runDesktopComposeUiTest(360, 640) {
        wrongLastGapOnASmallPhone()
        val verdict = onNodeWithText("Not quite").fetchSemanticsNode()
        var parent = verdict.parent
        while (parent != null) {
            assertTrue(androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange !in parent.config, "the verdict scrolls with the exercise")
            parent = parent.parent
        }
        listOf("Not quite", "Try again", "Done").forEach { label ->
            val box = onAllNodesWithText(label).fetchSemanticsNodes().last().let { n -> onNode(androidx.compose.ui.test.SemanticsMatcher("same node") { it.id == n.id }).getUnclippedBoundsInRoot() }
            assertTrue(box.top >= androidx.compose.ui.unit.Dp(0f) && box.bottom <= androidx.compose.ui.unit.Dp(640f), "$label at $box")
        }
    }

    /** UX-05: the summary leads with one primary action, within the first 600 dp; the details are folded below it. */
    @Test fun theSummaryPutsItsPrimaryActionFirst() = runDesktopComposeUiTest(360, 1400) {
        wrongLastGapOnASmallPhone()
        onNodeWithText("Done").performClick()
        waitForText("Your mistakes (1)")
        val primary = onAllNodesWithText("Next lesson:", substring = true).fetchSemanticsNodes().firstOrNull()
            ?: onAllNodesWithText("Back to home").fetchSemanticsNodes().first()
        val top = onNode(androidx.compose.ui.test.SemanticsMatcher("primary") { it.id == primary.id }).getUnclippedBoundsInRoot().top
        assertTrue(top < androidx.compose.ui.unit.Dp(600f), "primary action at $top")
        assertTrue(onAllNodesWithText("Your answer: zzqx").fetchSemanticsNodes().isEmpty(), "the mistakes are folded")
    }

    @Test fun theSummaryListsFirstTryMistakesAndPractisesThemAgain() = runDesktopComposeUiTest(800, 1700) {
        val app = TestApp(); app.profile()
        // A lesson that ends with a typed gap, so one wrong answer takes it to the summary.
        val lesson = com.polyglot.academy.core.content.Curriculum.of(LanguageCode.ENGLISH).lessons
            .first { it.exercises.last() is com.polyglot.academy.core.model.Exercise.FillInBlank }
        val gap = lesson.exercises.last() as com.polyglot.academy.core.model.Exercise.FillInBlank
        runBlocking { app.services.study.saveResumePoint(lesson, lesson.exercises.lastIndex) }
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.HOME), Route.LessonPlayer(lesson.id))) }
        waitUntil(timeoutMillis = 10_000) { onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
        onNode(hasSetTextAction()).performTextInput("zzqx")
        onNodeWithText("Check").performClick()
        waitForText("Not quite")
        onNodeWithText("Done").performClick()
        waitForText("Your mistakes (1)")
        // UX-05: the list is folded under its header; "Next" or "Back to home" comes first.
        assertTrue(onAllNodesWithText("Your answer: zzqx").fetchSemanticsNodes().isEmpty())
        onNodeWithText("Your mistakes (1)").performScrollTo().performClick()
        onNodeWithText("Your answer: zzqx").assertExists()
        onNodeWithText("Practise your mistake").performScrollTo().performClick()
        waitForText("Your mistakes again")
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
        onNode(hasSetTextAction()).performTextInput(gap.acceptedAnswers.first())
        onNodeWithText("Check").performClick()
        waitUntil(timeoutMillis = 5_000) { onAllNodesWithText("Done").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText("Done").performClick()
        waitForText("1 of 1 right this time")
        onNodeWithText("Back to the summary").performClick()
        waitForText("Your mistakes (1)")
    }

    private fun androidx.compose.ui.test.ComposeUiTest.tagged(tag: String) =
        onAllNodes(androidx.compose.ui.test.hasTestTag(tag)).fetchSemanticsNodes().size

    // The test window is drawn at density 2: 800 px is a 400 dp phone, 1400 px a 700 dp small tablet, 2400 px a 1200 dp desktop.
    @Test fun aPhoneHasTheBottomBarAndOneColumn() = runDesktopComposeUiTest(800, 1700) {
        val app = TestApp(); app.profile(); app.seedActivity()
        setContent { AppUnderTest(app) }
        waitForText("Daily goal")
        assertEquals(1, tagged("nav-bar")); assertEquals(0, tagged("nav-rail")); assertEquals(0, tagged("two-pane"))
    }

    @Test fun aSmallTabletHasASideRailAndOneColumn() = runDesktopComposeUiTest(1400, 1700) {
        val app = TestApp(); app.profile(); app.seedActivity()
        setContent { AppUnderTest(app) }
        waitForText("Daily goal")
        assertEquals(0, tagged("nav-bar")); assertEquals(1, tagged("nav-rail")); assertEquals(0, tagged("two-pane"))
        // The rail switches tabs like the bottom bar.
        onNodeWithText("Practice").performClick()
        waitForText("Review what you learned")
        assertEquals(1, tagged("nav-rail"))
    }

    @Test fun aWideWindowSplitsHomeIntoTwoPanes() = runDesktopComposeUiTest(2400, 1600) {
        val app = TestApp(); app.profile(); app.seedActivity()
        setContent { AppUnderTest(app) }
        waitForText("Daily goal")
        assertEquals(1, tagged("nav-rail")); assertEquals(1, tagged("two-pane"))
        // Today's plan on one side, the week on the other.
        val today = onAllNodes(hasText("Daily goal")).onFirst().fetchSemanticsNode().boundsInRoot
        val week = onNodeWithText("This week").fetchSemanticsNode().boundsInRoot
        assertTrue(week.left > today.right, "$today $week")
    }

    @Test fun aWideWindowShowsTheFeedbackBesideTheExercise() = runDesktopComposeUiTest(2400, 1600) {
        val app = TestApp(); app.profile()
        val lesson = com.polyglot.academy.core.content.Curriculum.of(LanguageCode.ENGLISH).lessons
            .first { it.exercises.last() is com.polyglot.academy.core.model.Exercise.FillInBlank }
        runBlocking { app.services.study.saveResumePoint(lesson, lesson.exercises.lastIndex) }
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.HOME), Route.LessonPlayer(lesson.id))) }
        waitUntil(timeoutMillis = 10_000) { onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText("feedback and its explanation appear here", substring = true).assertExists()
        onNode(hasSetTextAction()).performTextInput("zzqx")
        onNodeWithText("Check").performClick()
        waitForText("Not quite")
        val field = onNode(hasSetTextAction()).fetchSemanticsNode().boundsInRoot
        val feedback = onNodeWithText("Not quite").fetchSemanticsNode().boundsInRoot
        assertTrue(feedback.left > field.right, "$field $feedback")
        assertTrue(onAllNodesWithText("feedback and its explanation appear here", substring = true).fetchSemanticsNodes().isEmpty())
    }

    @Test fun anEmptyHistoryLeadsToTheLessons() = runDesktopComposeUiTest(800, 1700) {
        val app = TestApp(); app.profile()
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.ME), Route.History)) }
        waitForText("Your completed sessions will be listed here.")
        onNodeWithText("Go to the lessons").performClick()
        waitForText("Courses")
    }

    @Test fun aMissingItemSaysSoAndLeadsBack() = runDesktopComposeUiTest(800, 1700) {
        val app = TestApp(); app.profile()
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.HOME), Route.Material("no-such-material"))) }
        waitForText("Something went wrong")
        onNodeWithText("Back").performClick()
        waitUntil(timeoutMillis = 10_000) { onAllNodesWithText("Something went wrong").fetchSemanticsNodes().isEmpty() }
    }

    @Test fun aScreenReaderHearsWhatKindOfNoticeABannerIs() = runDesktopComposeUiTest(800, 400) {
        setContent {
            com.polyglot.academy.ui.designsystem.PolyglotTheme {
                androidx.compose.runtime.CompositionLocalProvider(com.polyglot.academy.ui.designsystem.LocalBannerKindLabel provides { k -> k.name }) {
                    com.polyglot.academy.ui.designsystem.Banner(com.polyglot.academy.ui.designsystem.BannerKind.WARNING, "Check the microphone")
                }
            }
        }
        val banner = onNode(hasText("Check the microphone")).fetchSemanticsNode().config
        assertEquals("WARNING", banner[androidx.compose.ui.semantics.SemanticsProperties.StateDescription])
    }

    /** A tick box says which task it ticks: alone, a screen reader said only "checkbox, not ticked". */
    @Test fun everyTaskOfThePlanHasANamedTickBox() = runDesktopComposeUiTest(800, 1700) {
        val app = TestApp(); app.profile(); app.seedActivity()
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.HOME), Route.Plan)) }
        waitUntil(timeoutMillis = 10_000) { onAllNodes(androidx.compose.ui.test.isToggleable()).fetchSemanticsNodes().isNotEmpty() }
        val names = onAllNodes(androidx.compose.ui.test.isToggleable()).fetchSemanticsNodes().map { n ->
            n.config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsProperties.ContentDescription) { null }?.joinToString().orEmpty()
        }
        assertTrue(names.all { it.isNotBlank() } && names.toSet().size > 1, names.toString())
    }

    /**
     * Everything that can be pressed on the main screens has a name a screen reader can say: its own text,
     * or a content description. One list of the screens, in both interface languages.
     */
    @Test fun everyPressableElementOnTheMainScreensHasAName() = runDesktopComposeUiTest(800, 1700) {
        val app = TestApp(); app.profile(); app.seedActivity()
        val screens: List<Route> = Tab.entries.map { Route.TabRoot(it) } + listOf(
            Route.Courses(), Route.Practice(com.polyglot.academy.ui.navigation.PracticeGroup.SPEAKING), Route.Review, Route.Mistakes, Route.Grammar, Route.Reading, Route.Listening, Route.SentenceListening,
            Route.SentenceWriting, Route.SpeedDrill, Route.GuidedDialogue, Route.Writing, Route.Pronunciation, Route.Letters,
            Route.SpeakingPath, Route.Phrasebook, Route.Vocabulary, Route.Library, Route.Search, Route.Plan, Route.Progress,
            Route.Scenarios, Route.Settings, Route.History, Route.PrivacyNotice, Route.WordLevels, Route.WordLevel(1), Route.RetentionCheck, Route.WeakSpot(com.polyglot.academy.core.learning.Weakness.TONES),
        ) + SettingsSection.entries.map { Route.SettingsPage(it) }
        var current by androidx.compose.runtime.mutableStateOf(screens.first())
        setContent { androidx.compose.runtime.key(current) { AppUnderTest(app, listOf(Route.TabRoot(Tab.HOME), current).distinct()) } }
        val unnamed = mutableListOf<String>()
        for (route in screens) {
            current = route
            waitForIdle()
            runCatching { waitUntil(timeoutMillis = 5_000) { onAllNodes(androidx.compose.ui.test.hasClickAction()).fetchSemanticsNodes().isNotEmpty() } }
            // Data arrives after the frame: the screen is checked once it has stopped growing, or what loads last is missed.
            var before = -1; var steady = 0
            repeat(60) {
                if (steady < 3) {
                    val now = onAllNodes(androidx.compose.ui.test.hasClickAction()).fetchSemanticsNodes().size
                    if (now == before) steady++ else { steady = 0; before = now }
                    Thread.sleep(40); mainClock.advanceTimeBy(50); waitForIdle()
                }
            }
            val pressable = onAllNodes(androidx.compose.ui.test.hasClickAction()).fetchSemanticsNodes()
            // Every screen has at least its back button or the tabs: none means the screen was not shown.
            assertTrue(pressable.isNotEmpty(),"$route showed ${pressable.size} pressable elements")
            val title = onAllNodes(androidx.compose.ui.test.isHeading()).fetchSemanticsNodes().size
            assertTrue(title > 0, "$route has no heading")
            pressable.forEach { n ->
                val cfg = n.config
                val named = listOf(androidx.compose.ui.semantics.SemanticsProperties.Text, androidx.compose.ui.semantics.SemanticsProperties.ContentDescription,
                    androidx.compose.ui.semantics.SemanticsProperties.EditableText).any { k -> cfg.contains(k) && cfg[k].toString().isNotBlank() && cfg[k].toString() != "[]" }
                if (!named) unnamed += "$route @ ${n.boundsInRoot}: $cfg"
            }
        }
        assertTrue(unnamed.isEmpty(), unnamed.joinToString(" | "))
    }

    @Test fun shadowingRecordsOnTheDeviceAndSaysHowLongTheLearnerSpoke() = runDesktopComposeUiTest(800, 1700) {
        // A microphone that hears 1.5 s of a tone, then silence until stopped.
        val heard = java.util.concurrent.atomic.AtomicInteger()
        val mic = object : com.polyglot.academy.core.speech.AudioCapture {
            override suspend fun availability() = com.polyglot.academy.core.speech.SpeechAvailability.AVAILABLE
            override fun record(sampleRate: Int) = kotlinx.coroutines.flow.flow {
                val chunk = sampleRate / 50
                var n = 0
                while (true) {
                    val out = ByteArray(chunk * 2)
                    if (n < 75) for (i in 0 until chunk) {
                        val v = (kotlin.math.sin(2 * kotlin.math.PI * 220 * (n * chunk + i) / sampleRate) * 9000).toInt()
                        out[2 * i] = v.toByte(); out[2 * i + 1] = (v shr 8).toByte()
                    }
                    emit(out); n++; heard.set(n)
                    kotlinx.coroutines.delay(5)
                }
            // On a real thread, as a microphone is: the test's own clock must not run the loop.
            }.flowOn(kotlinx.coroutines.Dispatchers.IO)
        }
        val app = TestApp(audioCapture = mic); app.profile()
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.PRACTICE), Route.Pronunciation)) }
        waitForText("Shadowing")
        onNodeWithText("Record").performScrollTo().performClick()
        waitForText("Stop")
        // Stop once the whole tone and some silence after it were recorded.
        waitUntil(timeoutMillis = 10_000) { heard.get() > 100 }
        onNodeWithText("Stop").performClick()
        waitUntil(timeoutMillis = 5_000) { onAllNodesWithText("You spoke for 1.5 s", substring = true).fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText("My recording").assertExists()
        onNodeWithText("deleted when you leave", substring = true).assertExists()
    }

    @Test fun aWordOfAnExampleCanBeTappedForItsMeaning() = runDesktopComposeUiTest(800, 1700) {
        val app = TestApp(); app.profile()
        val list = com.polyglot.academy.core.wordlist.WordLists.of(LanguageCode.ENGLISH)
        val entry = list.level(1).first { it.examples.isNotEmpty() }
        val sentence = entry.examples.first().sentence
        val tapped = com.polyglot.academy.core.stories.StoryText.tokens(sentence, LanguageCode.ENGLISH, list.tapTerms)
            .first { it.isWord && it.text.length > 2 && !it.text.equals(entry.term, ignoreCase = true) && list.lookup(it.text) != null }.text
        val target = list.lookup(tapped)!!
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.PRACTICE), Route.WordDetail(entry.id))) }
        waitForText("Tap a word to see its meaning.")
        onAllNodesWithText(tapped).onFirst().performScrollTo().performClick()
        waitForText("Add to my review")
        onAllNodesWithText(target.meaning.ar).onFirst().assertExists()
        // By its click action: the "no voice for this language" message of the test machine may cover the button.
        onNode(hasText("Add to my review") and androidx.compose.ui.test.hasClickAction())
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        waitUntil(timeoutMillis = 5_000) { onAllNodesWithText("your review", substring = true).fetchSemanticsNodes().isNotEmpty() }
        waitUntil(timeoutMillis = 5_000) { runBlocking { app.store.state(target.reviewId) != null } }
    }

    @Test fun offlineConversationRespondsToTypedReply() = runDesktopComposeUiTest(800, 1700) {
        val app = TestApp(); app.profile()
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.HOME), Route.Conversation("emma", "en_s_cafe"))) }
        waitForText("Hi there! What can I get you today?")
        onNodeWithText("Offline practice partner — scripted, not AI").assertExists()
        onNode(hasSetTextAction()).performTextInput("I'd like a coffee, please")
        onNodeWithText("Send", useUnmergedTree = true).also { }
        onNode(hasText("Send") or androidx.compose.ui.test.hasContentDescription("Send")).performClick()
        waitForText("Sure. Would you like anything to eat?")
    }

    @Test fun talkingFreelyHoldsCorrectionsUntilTheLearnerAsks() = runDesktopComposeUiTest(800, 1700) {
        val app = TestApp(); app.profile()
        runBlocking { app.store.updateProfile { it.copy(talkFreely = true) } }
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.HOME), Route.Conversation("emma", "en_s_cafe"))) }
        waitForText("Talking freely: corrections wait until the end.")
        // Close to the model answer, so the offline partner adds an optional alternative.
        onNode(hasSetTextAction()).performTextInput("I want a coffee please")
        onNode(androidx.compose.ui.test.hasContentDescription("Send")).performClick()
        waitForText("Sure. Would you like anything to eat?")
        assertTrue(onAllNodesWithText("Optional alternative").fetchSemanticsNodes().isEmpty(), "held during the conversation")
        onNodeWithText("Show corrections").performClick()
        waitForText("Optional alternative")
    }

    @Test fun enablingCloudAiRequiresConsent() = runDesktopComposeUiTest(800, 1700) {
        val app = TestApp(); app.profile()
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.ME), Route.SettingsPage(SettingsSection.PRIVACY))) }
        waitForText("Allow cloud AI")
        onNodeWithText("Allow cloud AI").performClick()
        waitForText("Before you turn on cloud AI")
        assertTrue(!runBlocking { app.store.currentSettings() }.privacy.cloudAiEnabled)
        onNodeWithText("I understand, turn on").performClick()
        waitUntil(timeoutMillis = 5_000) { runBlocking { app.store.currentSettings() }.privacy.cloudAiEnabled }
    }

    @Test fun audioIsTranscribedAfterTheModelDownloadIsConfirmed() = runDesktopComposeUiTest(800, 1700) {
        var ready = false
        var downloads = 0
        val fake = object : com.polyglot.academy.core.media.DeviceTranscriber {
            override val languages = setOf(LanguageCode.FRENCH)
            override val modelSizeBytes = 59_707_625L
            override fun isModelReady() = ready
            override suspend fun downloadModel(onProgress: (Float) -> Unit): Result<Unit> { downloads++; onProgress(1f); ready = true; return Result.success(Unit) }
            override fun deleteModel() { ready = false }
            override suspend fun transcribe(source: String, language: LanguageCode, onStage: (com.polyglot.academy.core.media.TranscriptionStage) -> Unit) =
                com.polyglot.academy.core.media.TranscriptionResult.Text("Bonjour à tous.", 3, truncated = false)
        }
        val app = TestApp(transcriber = fake); app.profile(learn = LanguageCode.FRENCH)
        val done = runBlocking {
            app.services.materials.import(LanguageCode.FRENCH, com.polyglot.academy.core.service.ImportInput("Cours", "audio/mpeg", "cours.mp3", 1000, null), false)
                .toList().last() as com.polyglot.academy.core.service.ImportProgress.Done
        }
        com.polyglot.academy.ui.feature.me.PendingMediaFiles.put(done.material.id, "/tmp/cours.mp3")
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.ME), Route.Material(done.material.id))) }
        waitForText("Download speech model (59 MB)")
        onNodeWithText("Download speech model (59 MB)").performScrollTo().performClick()
        waitForText("Download the speech model?")
        assertEquals(0, downloads, "nothing is downloaded before the learner agrees")
        onAllNodesWithText("Download speech model (59 MB)").fetchSemanticsNodes().size.let { assertTrue(it >= 2) }
        onAllNodesWithText("Download speech model (59 MB)")[1].performClick()
        waitForText("Transcribe")
        onNodeWithText("Transcribe").performScrollTo().performClick()
        waitUntil(timeoutMillis = 10_000) { runBlocking { app.store.materials(LanguageCode.FRENCH).first().single().extractedText == "Bonjour à tous." } }
        assertEquals(1, downloads)
        assertTrue(com.polyglot.academy.ui.feature.me.PendingMediaFiles.get(done.material.id) == null, "the private copy is let go")
    }

    @Test fun contentReportsAreSavedOnlyAfterTheLearnerSeesWhatTheFileHolds() = runDesktopComposeUiTest(800, 1700) {
        val app = TestApp(); app.profile()
        runBlocking { app.services.contentReports.report(LanguageCode.ENGLISH, "en_hello", "hello", com.polyglot.academy.core.model.ContentIssue.TRANSLATION, "odd") }
        val saved = mutableListOf<String>()
        val ui = object : com.polyglot.academy.ui.app.PlatformUi by com.polyglot.academy.ui.app.NoopPlatformUi {
            override suspend fun saveExport(fileName: String, content: String): String? { saved += content; return fileName }
        }
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.ME), Route.SettingsPage(SettingsSection.DATA)), ui) }
        waitForText("Export reports for reviewers")
        onNodeWithText("Export reports for reviewers").performScrollTo().performClick()
        waitForText("not your name", substring = true)
        assertTrue(saved.isEmpty(), "nothing is written before the learner agrees")
        onNodeWithText("Save the file").performClick()
        waitUntil(timeoutMillis = 5_000) { saved.size == 1 }
        assertTrue("en_hello" in saved.single() && "odd" in saved.single())
    }

    // Until 2026-11-07 the "delete everything" dialog also opened on top of this one, and its button wiped all data.
    @Test fun deletingContentReportsDeletesOnlyTheReports() = runDesktopComposeUiTest(800, 1700) {
        val app = TestApp(); app.profile()
        runBlocking { app.services.contentReports.report(LanguageCode.ENGLISH, "en_hello", "hello", com.polyglot.academy.core.model.ContentIssue.TRANSLATION, "odd") }
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.ME), Route.SettingsPage(SettingsSection.DATA))) }
        waitForText("Delete all reports")
        onNodeWithText("Delete all reports").performScrollTo().performClick()
        waitForText("Export them first", substring = true)
        // The page button and this dialog's title; the old second dialog added its own title and body (4 in all).
        assertEquals(2, onAllNodesWithText("Delete all reports").fetchSemanticsNodes().size, "one dialog only")
        onNode(hasText("Delete") and androidx.compose.ui.test.hasClickAction()).performClick()
        waitUntil(timeoutMillis = 5_000) { runBlocking { app.services.contentReports.all().isEmpty() } }
        assertEquals("Laila", runBlocking { app.store.profile.first().displayName })
    }

    @Test fun privacyPageIsReachedFromPrivacySettings() = runDesktopComposeUiTest(800, 1700) {
        val app = TestApp(); app.profile(ui = LanguageCode.ARABIC)
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.ME), Route.SettingsPage(SettingsSection.PRIVACY))) }
        waitForText("كيف تُعامَل بياناتك")
        onNodeWithText("كيف تُعامَل بياناتك").performClick()
        waitForText("ما قد يغادر الجهاز ومتى")
        onNodeWithText("مدة الاحتفاظ").performScrollTo()
        onNodeWithText("حذف بياناتك").performScrollTo()
        onNodeWithText("وليست سياسة الخصوصية القانونية", substring = true).performScrollTo()
    }

    @Test fun arabicInterfaceIsLocalized() = runDesktopComposeUiTest(800, 1700) {
        val app = TestApp(); app.profile(ui = LanguageCode.ARABIC)
        setContent { AppUnderTest(app) }
        waitForText("الرئيسية")
        // UX-02: the bar greets the learner by name.
        onNodeWithText("، Laila", substring = true).assertExists()
        // The tab bar appears before the home data is loaded; wait for it rather than racing it.
        waitForText("المقترح التالي")
    }

    @Test fun emptyReviewQueueShowsCaughtUpState() = runDesktopComposeUiTest(800, 1700) {
        val app = TestApp(); app.profile()
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.PRACTICE), Route.Review)) }
        waitForText("All caught up")
    }

    @Test fun providerScreenNeverClaimsConnectionWithoutVerification() = runDesktopComposeUiTest(800, 1700) {
        val app = TestApp(); app.profile()
        runBlocking { app.services.providers.saveConfig(com.polyglot.academy.core.ai.ProviderConfig(com.polyglot.academy.core.ai.ProviderId.OPENAI, enabled = true)) }
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.ME), Route.SettingsPage(SettingsSection.PROVIDERS))) }
        waitForText("Needs an API key")
        assertTrue(onAllNodesWithText("Connection verified").fetchSemanticsNodes().isEmpty())
    }

    @Test fun darkThemeRenders() = runDesktopComposeUiTest(800, 1700) {
        val app = TestApp(); app.profile(theme = ThemeMode.DARK); app.seedActivity()
        setContent { AppUnderTest(app) }
        waitForText("This week")
    }

    @Test fun writingPracticeRemembersTheSetAndPosition() = runDesktopComposeUiTest(800, 1700) {
        val app = TestApp(); app.profile(learn = LanguageCode.MANDARIN)
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.PRACTICE), Route.Characters)) }
        waitForText("Character 1 of", substring = true)
        // No missed characters yet, so that set is not offered.
        assertTrue(onAllNodesWithText("To practise again", substring = true).fetchSemanticsNodes().isEmpty())
        onNodeWithText("Word list 3").performClick()
        waitUntil(timeoutMillis = 10_000) { runBlocking { app.store.currentSettings().writingPractice.set == 3 } }
        waitForText("Character 1 of", substring = true)
        onNodeWithText("Next").performScrollTo().performClick()
        waitForText("Character 2 of", substring = true)
        waitUntil(timeoutMillis = 10_000) { runBlocking { app.store.currentSettings().writingPractice.position(3, false) == 1 } }
    }

    @Test fun missedCharactersCanBePractisedAgain() = runDesktopComposeUiTest(800, 1700) {
        val app = TestApp(); app.profile(learn = LanguageCode.MANDARIN)
        runBlocking { app.store.updateSettings { it.copy(writingPractice = it.writingPractice.checked('好', right = false).copy(set = -1)) } }
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.PRACTICE), Route.Characters)) }
        waitForText("To practise again (1)")
        waitForText("Character 1 of 1")
        assertTrue(onAllNodesWithText("你好").fetchSemanticsNodes().isNotEmpty(), "the character is shown with a word it appears in")
    }

    @Test fun arabicPhotoIsReadOnTheDeviceFromTheMaterialScreen() = runDesktopComposeUiTest(800, 1700) {
        val ocr = object : com.polyglot.academy.core.service.DeviceOcr {
            override val languages = setOf(LanguageCode.ARABIC)
            override suspend fun recognize(page: com.polyglot.academy.core.service.OcrPage, language: LanguageCode, traditionalChinese: Boolean) = "محطة القطار"
        }
        val app = TestApp(deviceOcr = ocr); app.profile(learn = LanguageCode.ARABIC)
        val photo = byteArrayOf(1, 2, 3)
        val done = runBlocking {
            app.services.materials.import(LanguageCode.ARABIC, com.polyglot.academy.core.service.ImportInput("Sign", "image/jpeg", "sign.jpg", 3, null, photo), false)
                .toList().last() as com.polyglot.academy.core.service.ImportProgress.Done
        }
        com.polyglot.academy.ui.feature.me.PendingOcrFiles.put(done.material.id, "image/jpeg", photo)
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.ME), Route.Material(done.material.id))) }
        waitForText("Read on this device")
        onNodeWithText("Read on this device").performClick()
        waitUntil(timeoutMillis = 10_000) {
            runBlocking { app.store.materials(LanguageCode.ARABIC).first().single().extractedText == "محطة القطار" }
        }
        waitForText("محطة القطار")
        assertTrue(!runBlocking { app.store.materials(LanguageCode.ARABIC).first().single() }.cloudProcessingAllowed)
    }

    @Test fun aLearnerAboveTheCourseIsToldWhatTheLevelsCover() = runDesktopComposeUiTest(800, 1700) {
        val app = TestApp(); app.profile(learn = LanguageCode.SPANISH, level = com.polyglot.academy.core.model.CefrLevel.C1)
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.LEARN))) }
        waitForText("Your level is above the built-in course")
        waitForText("there is no structured course at C1", substring = true)
        onNodeWithText("What each level covers").performScrollTo().performClick()
        onNodeWithText("No built-in material at this level").performScrollTo()
        onNodeWithText("no language has a C2 course", substring = true).performScrollTo()
    }

    @Test fun arabicLettersAreWrittenAndCheckedWithTheirDots() = runDesktopComposeUiTest(800, 1700) {
        val app = TestApp(); app.profile(learn = LanguageCode.ARABIC)
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.PRACTICE), Route.Letters)) }
        waitForText("Letter 1 of 28")
        val box = onNode(androidx.compose.ui.test.hasContentDescription("Writing box for", substring = true))
        // Alif: one stroke from top to bottom.
        box.performScrollTo().performTouchInput { swipe(androidx.compose.ui.geometry.Offset(width * 0.5f, height * 0.12f), androidx.compose.ui.geometry.Offset(width * 0.5f, height * 0.85f), 300) }
        onNodeWithText("Check").performScrollTo().performClick()
        waitForText("Well written", substring = true)
        // ب written without its dot: the dot is named, not just a low score.
        onNodeWithText("Next").performScrollTo().performClick()
        waitForText("Letter 2 of 28")
        box.performScrollTo().performTouchInput { swipe(androidx.compose.ui.geometry.Offset(width * 0.85f, height * 0.45f), androidx.compose.ui.geometry.Offset(width * 0.15f, height * 0.6f), 300) }
        onNodeWithText("Check").performScrollTo().performClick()
        waitForText("This letter has 1 dot under it. You wrote none.", substring = true)
        assertEquals(1, runBlocking { app.store.currentSettings() }.letterPositions[LanguageCode.ARABIC])
    }

    @Test fun cameraPhotoIsTurnedCroppedAndImported() = runDesktopComposeUiTest(800, 1700) {
        val ocr = object : com.polyglot.academy.core.service.DeviceOcr {
            override val languages = setOf(LanguageCode.ARABIC)
            override suspend fun recognize(page: com.polyglot.academy.core.service.OcrPage, language: LanguageCode, traditionalChinese: Boolean) = "مخرج"
        }
        val app = TestApp(deviceOcr = ocr); app.profile(learn = LanguageCode.ARABIC)
        val camera = object : com.polyglot.academy.ui.app.PlatformUi by com.polyglot.academy.ui.platform.DesktopPlatformUi() {
            override val canTakePhoto = true
            override suspend fun takePhoto() = PhotoTestImages.jpeg(200, 100)
        }
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.ME), Route.Library), camera) }
        waitForText("Take a photo")
        onNodeWithText("Take a photo").performScrollTo().performClick()
        waitForText("Crop the photo")
        onNodeWithText("Rotate").performScrollTo().performClick()
        // A quarter turn makes the landscape photo portrait.
        waitUntil(timeoutMillis = 10_000) { com.polyglot.academy.ui.feature.me.PendingPhoto.bytes?.let { PhotoTestImages.size(it) } == (100 to 200) }
        onNodeWithText("Use this photo").performScrollTo().performClick()
        waitForText("Read on this device")
        val material = runBlocking { app.store.materials(LanguageCode.ARABIC).first().single() }
        assertEquals(com.polyglot.academy.core.model.MaterialType.IMAGE, material.type)
        assertEquals(100 to 200, PhotoTestImages.size(com.polyglot.academy.ui.feature.me.PendingOcrFiles.get(material.id)!!.second))
        assertTrue(com.polyglot.academy.ui.feature.me.PendingPhoto.bytes == null, "the photo is not kept after import")
    }
}

object PhotoTestImages {
    fun jpeg(width: Int, height: Int): ByteArray {
        val surface = org.jetbrains.skia.Surface.makeRasterN32Premul(width, height)
        surface.canvas.clear(0xFFFFFFFF.toInt())
        surface.canvas.drawRect(org.jetbrains.skia.Rect.makeXYWH(0f, 0f, width / 2f, height / 2f), org.jetbrains.skia.Paint().apply { color = 0xFF000000.toInt() })
        return surface.makeImageSnapshot().encodeToData(org.jetbrains.skia.EncodedImageFormat.JPEG, 92)!!.bytes
    }

    fun size(bytes: ByteArray): Pair<Int, Int> = org.jetbrains.skia.Image.makeFromEncoded(bytes).let { it.width to it.height }
}
