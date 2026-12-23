package com.polyglot.academy.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.polyglot.academy.core.mandarin.InkPoint
import com.polyglot.academy.core.model.ThemeMode
import com.polyglot.academy.ui.designsystem.BarChart
import com.polyglot.academy.ui.designsystem.ChartPoint
import com.polyglot.academy.ui.designsystem.ChoiceCard
import com.polyglot.academy.ui.designsystem.FeedbackPanel
import com.polyglot.academy.ui.designsystem.PolyglotTheme
import com.polyglot.academy.ui.designsystem.ProgressRing
import com.polyglot.academy.ui.designsystem.StatusKind
import com.polyglot.academy.ui.designsystem.StrokeOrderPlayer
import com.polyglot.academy.ui.designsystem.VerdictBar
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Six core animations, each with and without reduced motion (MOT-07): two frames after the change the picture is
 * still moving with full motion, and already final with reduced motion. The clock is moved by hand.
 */
@OptIn(ExperimentalTestApi::class)
class MotionTest {
    /** Whether the picture two frames after [content] switches on differs from the picture three seconds later. */
    private fun ComposeUiTest.moves(reduced: Boolean, content: @Composable (on: Boolean) -> Unit): Boolean {
        var on by mutableStateOf(false)
        mainClock.autoAdvance = false
        setContent { PolyglotTheme(ThemeMode.LIGHT, reducedMotion = reduced) { content(on) } }
        mainClock.advanceTimeBy(500)
        on = true
        mainClock.advanceTimeBy(32)
        val early = onRoot().captureToImage().toPixelMap().buffer
        mainClock.advanceTimeBy(3_000)
        val late = onRoot().captureToImage().toPixelMap().buffer
        return !early.contentEquals(late)
    }

    private val ring: @Composable (Boolean) -> Unit = { on -> ProgressRing(if (on) 0.8f else 0f, description = "Goal") }
    private val bars: @Composable (Boolean) -> Unit = { on -> if (on) BarChart(listOf(ChartPoint("Mon", 3.0), ChartPoint("Tue", 8.0), ChartPoint("Wed", 5.0)), "Week") }
    private val feedback: @Composable (Boolean) -> Unit = { on -> if (on) FeedbackPanel(false, "Not quite", "It is “hello”.", cue = false) }
    private val verdict: @Composable (Boolean) -> Unit = { on -> if (on) VerdictBar(StatusKind.ERROR, "Not quite", "Next", {}, detail = "It is “hello”.") }
    private val choice: @Composable (Boolean) -> Unit = { on -> ChoiceCard("Coffee", on, onClick = {}) }
    private val strokes: @Composable (Boolean) -> Unit = { on ->
        if (on) StrokeOrderPlayer(listOf(listOf(InkPoint(0.2f, 0.3f), InkPoint(0.8f, 0.3f)), listOf(InkPoint(0.5f, 0.1f), InkPoint(0.5f, 0.9f))), "Stroke order", replay = 0)
    }

    @Test fun ringFills() = runDesktopComposeUiTest(300, 300) { assertTrue(moves(false, ring)) }
    @Test fun ringIsFullAtOnceWithReducedMotion() = runDesktopComposeUiTest(300, 300) { assertFalse(moves(true, ring)) }
    @Test fun barsGrow() = runDesktopComposeUiTest(400, 300) { assertTrue(moves(false, bars)) }
    @Test fun barsAreThereAtOnceWithReducedMotion() = runDesktopComposeUiTest(400, 300) { assertFalse(moves(true, bars)) }
    @Test fun aWrongAnswerPanelArrivesAndShakes() = runDesktopComposeUiTest(400, 300) { assertTrue(moves(false, feedback)) }
    @Test fun aWrongAnswerPanelIsStillWithReducedMotion() = runDesktopComposeUiTest(400, 300) { assertFalse(moves(true, feedback)) }
    @Test fun theVerdictBarSlidesIn() = runDesktopComposeUiTest(400, 400) { assertTrue(moves(false, verdict)) }
    @Test fun theVerdictBarIsThereAtOnceWithReducedMotion() = runDesktopComposeUiTest(400, 400) { assertFalse(moves(true, verdict)) }
    @Test fun aChosenCardChangesColourGradually() = runDesktopComposeUiTest(400, 200) { assertTrue(moves(false, choice)) }
    @Test fun aChosenCardChangesColourAtOnceWithReducedMotion() = runDesktopComposeUiTest(400, 200) { assertFalse(moves(true, choice)) }
    @Test fun strokeOrderIsDrawnStrokeByStroke() = runDesktopComposeUiTest(300, 300) { assertTrue(moves(false, strokes)) }
    @Test fun strokeOrderIsCompleteAtOnceWithReducedMotion() = runDesktopComposeUiTest(300, 300) { assertFalse(moves(true, strokes)) }
}
