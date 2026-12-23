package com.polyglot.academy.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.LocalPlatformWindowInsets
import androidx.compose.ui.platform.PlatformInsets
import androidx.compose.ui.platform.PlatformWindowInsets
import androidx.compose.ui.platform.PlatformWindowInsetsProviderNode
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.polyglot.academy.core.model.LanguageCode
import com.polyglot.academy.core.wordlist.WordLists
import com.polyglot.academy.ui.navigation.Route
import com.polyglot.academy.ui.navigation.SettingsSection
import com.polyglot.academy.ui.navigation.Tab
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The phone's keyboard, as the system reports it, never covers the field being typed in or what the typing finds. */
@OptIn(ExperimentalTestApi::class, InternalComposeUiApi::class)
class KeyboardTest {
    /** A system bar that is always there, and a keyboard that a test opens. */
    private class Phone : PlatformWindowInsets {
        var keyboard by mutableIntStateOf(0)
        override val navigationBars = PlatformInsets(bottom = BAR)
        override val systemBars = PlatformInsets(bottom = BAR)
        override val ime get() = PlatformInsets(bottom = keyboard)
    }

    private class InsetsNode(val phone: Phone) : PlatformWindowInsetsProviderNode() {
        override fun calculatePlatformInsets(ancestorWindowInsets: PlatformWindowInsets): PlatformWindowInsets = phone
    }

    private data class InsetsElement(val phone: Phone) : ModifierNodeElement<InsetsNode>() {
        override fun create() = InsetsNode(phone)
        override fun update(node: InsetsNode) = Unit
    }

    private fun ComposeUiTest.open(phone: Phone, vararg stack: Route) {
        val app = TestApp(); app.profile()
        setContent {
            CompositionLocalProvider(LocalPlatformWindowInsets provides phone) { Box(Modifier.then(InsetsElement(phone))) { AppUnderTest(app, stack.toList()) } }
        }
        waitUntil("a text field", timeoutMillis = 15_000) { onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun SemanticsNodeInteraction.box() = fetchSemanticsNode().let { it.positionInRoot.y..(it.positionInRoot.y + it.size.height) }

    private fun ComposeUiTest.typeWithKeyboard(phone: Phone, field: SemanticsNodeInteraction, height: Int, text: String) {
        field.performScrollTo().performClick(); waitForIdle()
        phone.keyboard = KEYBOARD; waitForIdle()
        field.performTextInput(text); waitForIdle()
        val box = field.box()
        assertTrue(box.start >= 0 && box.endInclusive <= height - KEYBOARD, "the field is at $box, the keyboard starts at ${height - KEYBOARD}")
    }

    @Test fun aWordSearchShowsItsFieldAndItsResult() {
        val word = runBlocking { WordLists.load(LanguageCode.ENGLISH) }.entries.first { it.rank > 60 && it.term.length >= 6 }.term
        runDesktopComposeUiTest(720, 1560) {
            val phone = Phone(); open(phone, Route.TabRoot(Tab.PRACTICE), Route.WordLevel(1))
            typeWithKeyboard(phone, onAllNodes(hasSetTextAction()).onFirst(), 1560, word)
            val result = onAllNodes(hasText(word) and !hasSetTextAction()).onFirst().box()
            assertTrue(result.start >= 0 && result.endInclusive <= 1560 - KEYBOARD, "the result \"$word\" is at $result")
        }
    }

    @Test fun theLastFieldOfAPageStaysAboveTheKeyboard() = runDesktopComposeUiTest(720, 1560) {
        val phone = Phone(); open(phone, Route.TabRoot(Tab.ME), Route.SettingsPage(SettingsSection.VOICE))
        typeWithKeyboard(phone, onAllNodes(hasSetTextAction()).onLast(), 1560, "a")
    }

    @Test fun aSettingsPageOnATabletStaysAboveTheKeyboard() = runDesktopComposeUiTest(2560, 1100) {
        val phone = Phone(); open(phone, Route.TabRoot(Tab.ME), Route.SettingsPage(SettingsSection.VOICE))
        typeWithKeyboard(phone, onAllNodes(hasSetTextAction()).onLast(), 1100, "a")
    }

    @Test fun theConversationSitsRightOnTheKeyboard() = runDesktopComposeUiTest(720, 1560) {
        val phone = Phone(); open(phone, Route.TabRoot(Tab.HOME), Route.Conversation("emma", "en_s_cafe"))
        val field = onAllNodes(hasSetTextAction()).onLast()
        waitForIdle(); mainClock.advanceTimeBy(5_000); waitForIdle()
        val before = field.box()
        phone.keyboard = KEYBOARD; waitForIdle()
        val after = field.box()
        assertEquals(1560 - BAR - before.endInclusive, 1560 - KEYBOARD - after.endInclusive, "the space under the field, before $before, after $after")
    }

    /** The notices above a conversation give way to the keyboard; the reply field and its buttons keep their size. */
    @Test fun theReplyFieldKeepsItsSizeUnderTheNotices() = runDesktopComposeUiTest(720, 1360) {
        val phone = Phone(); open(phone, Route.TabRoot(Tab.HOME), Route.Conversation("emma"))
        waitForIdle(); mainClock.advanceTimeBy(5_000); waitForIdle()
        val field = onAllNodes(hasSetTextAction()).onLast(); val mic = onNode(hasContentDescription("speaking", substring = true) or hasContentDescription("Voice", substring = true))
        val before = field.box(); val micBefore = mic.box()
        phone.keyboard = KEYBOARD; waitForIdle()
        val moved = KEYBOARD - BAR
        assertEquals(before.start - moved to before.endInclusive - moved, field.box().let { it.start to it.endInclusive }, "the field")
        assertEquals(micBefore.start - moved to micBefore.endInclusive - moved, mic.box().let { it.start to it.endInclusive }, "the microphone")
    }

    /** The system bar is behind the keyboard, so it is not counted a second time as an empty strip above it. */
    @Test fun aPageEndsRightWhereTheKeyboardStarts() = runDesktopComposeUiTest(720, 1560) {
        val phone = Phone(); open(phone, Route.TabRoot(Tab.PRACTICE), Route.WordLevel(1))
        val page = onAllNodes(hasScrollAction()).onFirst()
        assertEquals(1560f - BAR, page.box().endInclusive)
        phone.keyboard = KEYBOARD; waitForIdle()
        assertEquals(1560f - KEYBOARD, page.box().endInclusive)
    }

    private companion object { const val BAR = 48; const val KEYBOARD = 600 }
}
