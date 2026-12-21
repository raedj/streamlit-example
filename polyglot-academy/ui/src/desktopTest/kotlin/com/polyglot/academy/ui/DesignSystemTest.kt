package com.polyglot.academy.ui

import androidx.compose.animation.core.SnapSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import com.polyglot.academy.ui.designsystem.LOADING_GRACE_MILLIS
import com.polyglot.academy.ui.designsystem.MotionPrefs
import com.polyglot.academy.ui.designsystem.MotionToken
import com.polyglot.academy.ui.designsystem.PolyglotTheme
import com.polyglot.academy.ui.designsystem.StateView
import com.polyglot.academy.ui.designsystem.StatusChip
import com.polyglot.academy.ui.designsystem.StatusKind
import com.polyglot.academy.ui.designsystem.StickyActions
import com.polyglot.academy.ui.designsystem.VerdictBar
import com.polyglot.academy.ui.designsystem.ViewState
import com.polyglot.academy.core.model.ThemeMode
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** UX-23 components and MOT-02 motion tokens. */
@OptIn(ExperimentalTestApi::class)
class DesignSystemTest {
    @Test fun motionTokensJumpWhenReducedAndFollowTheTableOtherwise() {
        val normal = MotionPrefs(reduced = false); val reduced = MotionPrefs(reduced = true)
        assertEquals(listOf(100, 150, 250, 400), MotionToken.entries.map { normal.duration(it) })
        assertTrue(MotionToken.entries.all { reduced.duration(it) == 0 })
        assertEquals(250, assertIs<TweenSpec<Float>>(normal.tween<Float>(MotionToken.MEDIUM)).durationMillis)
        assertIs<SnapSpec<Float>>(reduced.tween<Float>(MotionToken.MEDIUM))
        assertIs<SnapSpec<Float>>(reduced.linear<Float>(900))
        assertIs<SnapSpec<Float>>(reduced.gentleSpring<Float>())
        assertIs<SpringSpec<Float>>(normal.gentleSpring<Float>())
        // Nothing that gates an answer may be slower than SHORT (13-ANIMATION-SPECIFICATION rule 1).
        assertTrue(MotionToken.SHORT.millis <= 150)
    }

    /** MOT-02/MOT-05: durations come from the tokens, and screens never build animation specs themselves. */
    @Test fun noLiteralDurationsOrRawSpecsInScreens() {
        val root = File("src/commonMain/kotlin/com/polyglot/academy/ui")
        assertTrue(root.isDirectory)
        val literal = Regex("""tween\(\s*\d|durationMillis\s*=\s*\d|dampingRatio\s*=\s*\d|stiffness\s*=\s*\d|motion\.duration\(\s*\d""")
        val raw = Regex("""(?<!motion\.)\b(tween|spring|infiniteRepeatable|keyframes)\(""")
        val found = root.walkTopDown().filter { it.isFile && it.extension == "kt" }.flatMap { f ->
            val rel = f.relativeTo(root).invariantSeparatorsPath
            f.readLines().mapIndexedNotNull { i, line ->
                val code = line.substringBefore("//")
                when {
                    rel == "designsystem/Tokens.kt" -> null
                    literal.containsMatchIn(code) -> "$rel:${i + 1}: literal duration: ${line.trim()}"
                    !rel.startsWith("designsystem/") && raw.containsMatchIn(code) -> "$rel:${i + 1}: use PolyglotTheme.motion: ${line.trim()}"
                    else -> null
                }
            }
        }.toList()
        assertTrue(found.isEmpty(), found.joinToString("\n"))
    }

    @Test fun theVerdictBarSaysTheResultInWordsAndMovesOn() = runDesktopComposeUiTest(400, 600) {
        var next = 0
        setContent { PolyglotTheme(ThemeMode.DARK) { VerdictBar(StatusKind.ERROR, "Not quite", "Next", { next++ }, detail = "It is “hello”.") } }
        onNode(hasText("Not quite") and SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion), useUnmergedTree = false).assertExists()
        onNodeWithText("It is “hello”.").assertExists()
        onNode(hasText("Next") and hasClickAction()).performClick()
        assertEquals(1, next)
    }

    @Test fun stickyActionsKeepOnePrimaryAndAnOptionalSecondary() = runDesktopComposeUiTest(400, 600) {
        var which = ""
        setContent { PolyglotTheme(ThemeMode.LIGHT, rtl = true) { StickyActions("Continue", { which = "p" }, primaryEnabled = false, secondary = "Later", onSecondary = { which = "s" }) } }
        onNode(hasText("Continue") and hasClickAction()).assertIsNotEnabled()
        onNode(hasText("Later") and hasClickAction()).assertIsEnabled().performClick()
        assertEquals("s", which)
    }

    @Test fun theStatusChipMergesIconAndText() = runDesktopComposeUiTest(400, 300) {
        setContent { PolyglotTheme(ThemeMode.LIGHT) { StatusChip(StatusKind.SUCCESS, "Practised") } }
        onNodeWithText("Practised").assertExists()
    }

    @Test fun loadingStaysBlankBrieflyThenShowsThePlaceholder() = runDesktopComposeUiTest(400, 600) {
        mainClock.autoAdvance = false
        setContent { PolyglotTheme(ThemeMode.LIGHT, reducedMotion = true) { StateView(ViewState.Loading("Loading lessons")) } }
        mainClock.advanceTimeBy(LOADING_GRACE_MILLIS / 2)
        onNode(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("Loading lessons"))).assertDoesNotExist()
        mainClock.advanceTimeBy(LOADING_GRACE_MILLIS)
        onNode(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("Loading lessons"))).assertExists()
    }

    @Test fun failedAndOfflineStatesOfferTheRetry() = runDesktopComposeUiTest(400, 800) {
        var retries = 0
        setContent { PolyglotTheme(ThemeMode.DARK) { StateView(ViewState.Offline("You are offline", "Lessons still work.", "Try again") { retries++ }) } }
        onNodeWithText("You are offline").assertExists()
        onNode(hasText("Try again") and hasClickAction()).performClick()
        assertEquals(1, retries)
    }
}
