package com.polyglot.academy.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import com.polyglot.academy.core.tutor.Accessory
import com.polyglot.academy.core.tutor.AvatarSpec
import com.polyglot.academy.core.tutor.HairStyle
import com.polyglot.academy.ui.designsystem.AvatarState
import com.polyglot.academy.ui.designsystem.LoadingPlaceholder
import com.polyglot.academy.ui.designsystem.LocalMotionProbe
import com.polyglot.academy.ui.designsystem.MicButton
import com.polyglot.academy.ui.designsystem.MicVisualState
import com.polyglot.academy.ui.designsystem.PolyglotTheme
import com.polyglot.academy.core.model.ThemeMode
import com.polyglot.academy.ui.designsystem.TutorAvatar
import com.polyglot.academy.ui.navigation.Route
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Moving parts redraw without recomposing, and stop when nothing is happening (MOT-03, MOT-17, NEW-06, MOT-13).
 * The clock is moved by hand one frame (16 ms) at a time.
 */
@OptIn(ExperimentalTestApi::class)
class MotionEfficiencyTest {
    private val compositions = mutableMapOf<String, Int>()
    private var draws = 0
    private val counted = Modifier.drawWithContent { draws++; drawContent() }
    private val avatar = AvatarSpec(0xFFF1C7A5, 0xFF8A5A2B, HairStyle.LONG, 0xFF2F7DE1, Accessory.EARRINGS)

    private fun ComposeUiTest.show(content: @Composable () -> Unit) {
        mainClock.autoAdvance = false
        setContent {
            CompositionLocalProvider(LocalMotionProbe provides { name -> compositions[name] = (compositions[name] ?: 0) + 1 }) {
                PolyglotTheme(ThemeMode.LIGHT) { content() }
            }
        }
        frames(500)
        compositions.clear(); draws = 0
    }

    private fun ComposeUiTest.frames(millis: Long) = repeat((millis / 16).toInt()) { mainClock.advanceTimeBy(16) }

    @Test fun aTalkingTutorRedrawsWithoutRecomposing() = runDesktopComposeUiTest(300, 300) {
        show { TutorAvatar(avatar, "Tutor", counted, size = 120.dp, state = AvatarState.SPEAKING, speakingWord = "hello") }
        frames(1000)
        assertTrue(draws >= 30, "the avatar should still move: $draws frames drawn")
        assertTrue((compositions["avatar"] ?: 0) <= 5, "recomposed ${compositions["avatar"]} times in a second (5 at most)")
    }

    @Test fun aTutorAtRestHoldsStillAfterThreeBreaths() = runDesktopComposeUiTest(300, 300) {
        show { TutorAvatar(avatar, "Tutor", counted, size = 120.dp) }
        frames(13_000)
        draws = 0
        frames(3_000)
        // Only blinking is left: at most two blinks in three seconds, two frames each.
        assertTrue(draws <= 4, "$draws frames drawn in 3 s at rest")
    }

    @Test fun thinkingDotsMoveEightTimesASecond() = runDesktopComposeUiTest(300, 300) {
        show { TutorAvatar(avatar, "Tutor", counted, size = 120.dp, state = AvatarState.THINKING) }
        frames(1000)
        assertTrue(draws in 6..10, "$draws frames drawn in a second of thinking")
    }

    @Test fun thinkingDotsStandStillWhileTheModelRunsHere() = runDesktopComposeUiTest(300, 300) {
        show { TutorAvatar(avatar, "Tutor", counted, size = 120.dp, state = AvatarState.THINKING, thinkingStill = true) }
        frames(1000)
        assertTrue(draws <= 1, "$draws frames drawn while the model on the device is thinking")
    }

    @Test fun loadingAndTheMicrophonePulseWithoutRecomposing() = runDesktopComposeUiTest(400, 800) {
        show {
            androidx.compose.foundation.layout.Column {
                LoadingPlaceholder("Loading")
                MicButton(MicVisualState.LISTENING, "Microphone", "Listening", {})
            }
        }
        frames(1000)
        assertTrue((compositions["loading"] ?: 0) <= 2, "loading recomposed ${compositions["loading"]} times")
        assertTrue((compositions["mic"] ?: 0) <= 2, "microphone recomposed ${compositions["mic"]} times")
    }

    @Test fun theBreathingCircleMovesWithoutRecomposingTheScreen() = runDesktopComposeUiTest(720, 1600) {
        val app = TestApp(); app.profile()
        setContent {
            CompositionLocalProvider(LocalMotionProbe provides { name -> compositions[name] = (compositions[name] ?: 0) + 1 }) {
                AppUnderTest(app, listOf(Route.Relax))
            }
        }
        waitUntil(timeoutMillis = 10_000) { onAllNodes(androidx.compose.ui.test.hasText("Begin")).fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText("Begin").performScrollTo().performClick()
        mainClock.autoAdvance = false
        repeat(10) { app.clock.current += 16; mainClock.advanceTimeBy(16) }
        compositions.clear()
        // Two seconds of breathing: the seconds on screen change twice.
        repeat(125) { app.clock.current += 16; mainClock.advanceTimeBy(16) }
        val n = compositions["relax"] ?: 0
        assertTrue(n in 1..5, "the relaxation screen recomposed $n times in 2 s")
    }
}
