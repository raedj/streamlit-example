package com.polyglot.academy.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.polyglot.academy.core.model.MotionPreference
import com.polyglot.academy.ui.app.NoopPlatformUi
import com.polyglot.academy.ui.app.PlatformUi
import com.polyglot.academy.ui.designsystem.LocalMotionProbe
import com.polyglot.academy.ui.navigation.Route
import com.polyglot.academy.ui.navigation.Tab
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals

/** The app follows the phone's "remove animations" unless the learner chose otherwise (MOT-04, MOT-05). */
@OptIn(ExperimentalTestApi::class)
class ReducedMotionTest {
    private var last = ""
    private fun phone(removesAnimations: Boolean): PlatformUi = object : PlatformUi by NoopPlatformUi {
        override fun systemReducesMotion() = removesAnimations
    }

    @Test fun theAppFollowsThePhoneUntilTheLearnerChooses() = runDesktopComposeUiTest(720, 1600) {
        val app = TestApp(); app.profile()
        runBlocking { app.store.updateSettings { it.copy(accessibility = it.accessibility.copy(reducedMotion = false)) } }
        setContent {
            CompositionLocalProvider(LocalMotionProbe provides { name -> if (name == "reduced" || name == "full") last = name }) {
                AppUnderTest(app, listOf(Route.TabRoot(Tab.HOME)), platformUi = phone(removesAnimations = true))
            }
        }
        waitUntil(timeoutMillis = 10_000) { last == "reduced" }
        runBlocking { app.store.updateSettings { it.copy(accessibility = it.accessibility.withMotion(MotionPreference.FULL)) } }
        waitUntil(timeoutMillis = 10_000) { last == "full" }
    }

    @Test fun anEarlierReduceMotionSwitchStillCounts() = runDesktopComposeUiTest(720, 1600) {
        val app = TestApp(); app.profile() // saves the old switch as on
        setContent {
            CompositionLocalProvider(LocalMotionProbe provides { name -> if (name == "reduced" || name == "full") last = name }) {
                AppUnderTest(app, listOf(Route.TabRoot(Tab.HOME)), platformUi = phone(removesAnimations = false))
            }
        }
        // Until the saved settings are read the app uses the defaults, so wait for them rather than the first frame.
        waitUntil(timeoutMillis = 10_000) { last == "reduced" }
        mainClock.advanceTimeBy(1_000)
        assertEquals("reduced", last)
    }

    /** MOT-05: with reduced motion the conversation jumps to the newest message instead of gliding there. */
    @Test fun theConversationJumpsToTheNewestMessage() = runDesktopComposeUiTest(720, 1000) {
        val app = TestApp(); app.profile()
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.HOME), Route.Conversation("emma", "en_s_cafe"))) }
        waitUntil(timeoutMillis = 10_000) { onAllNodes(hasText("Hi there! What can I get you today?")).fetchSemanticsNodes().isNotEmpty() }
        onNode(hasSetTextAction()).performTextInput("I'd like a coffee, please")
        mainClock.autoAdvance = false
        onNode(hasContentDescription("Send")).performClick()
        // The partner answers in real time: move the clock one frame at a time until the answer is there.
        val answer = "Sure. Would you like anything to eat?"
        var frames = 0
        while (onAllNodes(hasText(answer)).fetchSemanticsNodes().isEmpty() && frames < 600) { Thread.sleep(10); mainClock.advanceTimeByFrame(); frames++ }
        mainClock.advanceTimeByFrame()
        val now = onNodeWithText(answer).getUnclippedBoundsInRoot()
        mainClock.advanceTimeBy(2_000)
        assertEquals(now, onNodeWithText(answer).getUnclippedBoundsInRoot(), "the answer was still moving a frame after it appeared")
    }
}
