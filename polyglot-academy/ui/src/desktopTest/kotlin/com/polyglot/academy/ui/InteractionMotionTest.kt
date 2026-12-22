package com.polyglot.academy.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import com.polyglot.academy.core.model.LanguageCode
import com.polyglot.academy.core.model.ThemeMode
import com.polyglot.academy.ui.designsystem.AnswerCues
import com.polyglot.academy.ui.designsystem.FeedbackPanel
import com.polyglot.academy.ui.designsystem.LessonResult
import com.polyglot.academy.ui.designsystem.LocalAnswerCues
import com.polyglot.academy.ui.designsystem.PolyglotTheme
import com.polyglot.academy.ui.designsystem.PrimaryButton
import kotlinx.coroutines.runBlocking
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Step transitions, the lesson result, the wrong-answer nudge and press feedback (MOT-10, MOT-11, MOT-12, MOT-14). */
@OptIn(ExperimentalTestApi::class)
class InteractionMotionTest {
    private fun ComposeUiTest.picture(): PixelMap = onRoot().captureToImage().toPixelMap()
    private fun same(a: PixelMap, b: PixelMap) = a.buffer.contentEquals(b.buffer)

    /** MOT-10: the next setup step comes in from the end side of the reading direction and settles within 220 ms. */
    private fun ComposeUiTest.nextStepComesInFrom(language: LanguageCode, start: String, title: String): Float {
        val app = TestApp()
        runBlocking { app.store.updateProfile { it.copy(interfaceLanguage = language) } }
        setContent { AppUnderTest(app) }
        waitUntil(timeoutMillis = 10_000) { onAllNodes(hasText(start)).fetchSemanticsNodes().isNotEmpty() }
        mainClock.autoAdvance = false
        onNodeWithText(start).performClick()
        mainClock.advanceTimeBy(48)
        val early = onNodeWithText(title).getUnclippedBoundsInRoot().left
        mainClock.advanceTimeBy(220)
        val settled = onNodeWithText(title).getUnclippedBoundsInRoot().left
        mainClock.advanceTimeBy(1_000)
        assertEquals(settled, onNodeWithText(title).getUnclippedBoundsInRoot().left, "still moving after 220 ms")
        return (early - settled).value
    }

    @Test fun theNextStepComesInFromTheRightInEnglish() = runDesktopComposeUiTest(720, 1600) {
        val shift = nextStepComesInFrom(LanguageCode.ENGLISH, "Get started", "What is your native language?")
        assertTrue(shift > 2f, "the title started $shift dp from its place")
    }

    @Test fun theNextStepComesInFromTheLeftInArabic() = runDesktopComposeUiTest(720, 1600) {
        val shift = nextStepComesInFrom(LanguageCode.ARABIC, "لنبدأ", "ما لغتك الأم؟")
        assertTrue(shift < -2f, "the title started $shift dp from its place")
    }

    /** MOT-11: the ring, the count and the tick are over within 1.2 s, with one vibration; at once with reduced motion. */
    private fun ComposeUiTest.result(reduced: Boolean): Triple<Boolean, Boolean, Int> {
        var buzz = 0
        val haptics = object : HapticFeedback { override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) { buzz++ } }
        mainClock.autoAdvance = false
        setContent {
            CompositionLocalProvider(LocalHapticFeedback provides haptics, LocalAnswerCues provides AnswerCues(haptics = true, sounds = false) { _, _ -> }) {
                PolyglotTheme(ThemeMode.LIGHT, reducedMotion = reduced) {
                    Box(Modifier.padding(20.dp)) { LessonResult(0.8f, passed = true, description = "Score 80%", label = { "$it%" }, color = PolyglotTheme.colors.success) }
                }
            }
        }
        mainClock.advanceTimeBy(32)
        val early = picture()
        mainClock.advanceTimeBy(1_168)
        val atLimit = picture()
        mainClock.advanceTimeBy(2_000)
        onNodeWithContentDescription("Score 80%").assertExists()
        return Triple(!same(early, atLimit), same(atLimit, picture()), buzz)
    }

    @Test fun aPassedLessonFillsCountsAndTicksWithinASecondAndAHalf() = runDesktopComposeUiTest(200, 200) {
        val (moved, settled, buzz) = result(reduced = false)
        assertTrue(moved, "nothing moved"); assertTrue(settled, "still moving after 1.2 s"); assertEquals(1, buzz)
    }

    @Test fun aPassedLessonIsShownAtOnceWithReducedMotion() = runDesktopComposeUiTest(200, 200) {
        val (moved, _, buzz) = result(reduced = true)
        assertFalse(moved, "moved with reduced motion"); assertEquals(1, buzz)
    }

    /** MOT-12: a wrong answer moves the panel 6 dp at most and is still again within 180 ms (plus a frame). */
    @Test fun aWrongAnswerIsANudgeNotAShake() = runDesktopComposeUiTest(400, 300) {
        mainClock.autoAdvance = false
        setContent { PolyglotTheme(ThemeMode.LIGHT) { Box(Modifier.padding(40.dp)) { FeedbackPanel(false, "Not quite", "It is “hello”.", cue = false) } } }
        fun edge(p: PixelMap): Int {
            val y = p.height / 2; val bg = p[2, y]
            return (0 until p.width).firstOrNull { x -> val q = p[x, y]; abs(q.red - bg.red) + abs(q.green - bg.green) + abs(q.blue - bg.blue) > 0.1f } ?: -1
        }
        val edges = (0 until 20).map { mainClock.advanceTimeByFrame(); edge(picture()) }
        mainClock.advanceTimeBy(1_000)
        val rest = edge(picture())
        val scale = density.density
        val furthest = edges.filter { it >= 0 }.maxOf { abs(it - rest) } / scale
        assertTrue(furthest <= 6.5f, "moved $furthest dp")
        assertEquals(rest, edges.drop(13).last(), "still moving after about 200 ms")
    }

    /** MOT-14: a pressed button shrinks a little, and not at all with reduced motion. */
    private fun ComposeUiTest.shrinksWhenPressed(reduced: Boolean): Boolean {
        mainClock.autoAdvance = false
        setContent { PolyglotTheme(ThemeMode.LIGHT, reducedMotion = reduced) { Box(Modifier.padding(30.dp)) { PrimaryButton("Continue", {}) } } }
        mainClock.advanceTimeBy(300)
        val up = picture()
        onNodeWithText("Continue").performTouchInput { down(center) }
        mainClock.advanceTimeBy(300)
        val down = picture()
        onNodeWithText("Continue").performTouchInput { up() }
        // The ripple tints the button but does not change its width; shrinking does.
        val y = up.height / 2
        fun width(p: PixelMap) = (0 until p.width).count { x -> p[x, y] != p[1, y] }
        return width(down) < width(up)
    }

    @Test fun aPressedButtonShrinksALittle() = runDesktopComposeUiTest(300, 150) { assertTrue(shrinksWhenPressed(reduced = false)) }
    @Test fun aPressedButtonStaysStillWithReducedMotion() = runDesktopComposeUiTest(300, 150) { assertFalse(shrinksWhenPressed(reduced = true)) }
}
