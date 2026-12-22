package com.polyglot.academy.ui

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.polyglot.academy.ui.navigation.Route
import com.polyglot.academy.ui.navigation.SettingsSection
import com.polyglot.academy.ui.navigation.Tab
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** UX-16: at 1280 dp no more than 30% of the window is empty at the sides, and a phone still gets one column. */
@OptIn(ExperimentalTestApi::class)
class WideLayoutTest {
    private val screens = mapOf(
        "learn" to listOf(Route.TabRoot(Tab.LEARN)), "practice" to listOf(Route.TabRoot(Tab.PRACTICE)), "me" to listOf(Route.TabRoot(Tab.ME)),
        "progress" to listOf(Route.TabRoot(Tab.ME), Route.Progress), "settings" to listOf(Route.TabRoot(Tab.ME), Route.Settings),
    )

    private fun ComposeUiTest.panes() = onAllNodesWithTag("two-pane").fetchSemanticsNodes()

    @Test fun mainScreensFillAWideWindow() = screens.forEach { (name, stack) ->
        runDesktopComposeUiTest(2560, 1600) { // 1280 x 800 dp
            val app = TestApp(); app.profile(); app.seedActivity()
            setContent { AppUnderTest(app, stack) }
            waitUntil("$name has two panes", timeoutMillis = 10_000) { panes().isNotEmpty() }
            val width = panes().first().boundsInRoot.width
            assertTrue(width >= 0.7f * 2560, "$name uses ${(width / 25.6f).toInt()}% of the width")
        }
    }

    @Test fun aPhoneKeepsOneColumn() = screens.forEach { (name, stack) ->
        runDesktopComposeUiTest(720, 1560) {
            val app = TestApp(); app.profile(); app.seedActivity()
            setContent { AppUnderTest(app, stack) }
            waitUntil(timeoutMillis = 10_000) { onAllNodesWithText(mapOf("learn" to "Learn", "practice" to "Practice", "me" to "Laila", "progress" to "Progress", "settings" to "Appearance").getValue(name)).fetchSemanticsNodes().isNotEmpty() }
            mainClock.advanceTimeBy(1_000); waitForIdle()
            assertEquals(0, panes().size, name)
        }
    }

    @Test fun settingsKeepTheirListBesideTheOpenPage() = runDesktopComposeUiTest(2560, 1600) {
        val app = TestApp(); app.profile()
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.ME), Route.SettingsPage(SettingsSection.ABOUT))) }
        waitUntil(timeoutMillis = 10_000) { onAllNodesWithText("Running on:", substring = true).fetchSemanticsNodes().isNotEmpty() }
        onNode(hasText("Accessibility") and !isSelected()).performClick()
        waitUntil(timeoutMillis = 10_000) { onAllNodesWithText("Running on:", substring = true).fetchSemanticsNodes().isEmpty() }
        val list = onNode(hasText("Accessibility") and isSelected()).fetchSemanticsNode().boundsInRoot
        val page = onAllNodesWithText("Higher contrast").onFirst().fetchSemanticsNode().boundsInRoot
        assertTrue(page.left >= list.right, "$list $page")
        // Back leaves the settings instead of walking through every page that was opened.
        onNode(androidx.compose.ui.test.hasContentDescription("Back")).performClick()
        waitUntil(timeoutMillis = 10_000) { onAllNodesWithText("Laila").fetchSemanticsNodes().isNotEmpty() }
    }
}
