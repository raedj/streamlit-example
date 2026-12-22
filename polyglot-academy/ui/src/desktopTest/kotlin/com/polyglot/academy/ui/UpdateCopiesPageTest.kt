package com.polyglot.academy.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.polyglot.academy.core.service.PlatformServices
import com.polyglot.academy.core.service.UpdateCopy
import com.polyglot.academy.core.util.toLocalMinute
import com.polyglot.academy.ui.navigation.Route
import com.polyglot.academy.ui.navigation.SettingsSection
import com.polyglot.academy.ui.navigation.Tab
import com.polyglot.academy.ui.platform.DesktopPlatformServices
import kotlin.test.Test
import kotlin.test.assertEquals

/** NEW-05: the data page offers the copies made before updates, asks first, and says nothing when there are none. */
@OptIn(ExperimentalTestApi::class)
class UpdateCopiesPageTest {
    private var copies = listOf(UpdateCopy("copy-2", 2, TEST_NOW - 60_000, 9), UpdateCopy("copy-1", 1, TEST_NOW - 86_400_000, 9))
    private val asked = mutableListOf<String>()
    private val platform = object : PlatformServices by DesktopPlatformServices() {
        override suspend fun updateCopies() = copies
        override suspend fun deleteUpdateCopies() { copies = emptyList() }
        override suspend fun restoreUpdateCopy(id: String) { asked += id }
    }
    private val page = listOf(Route.TabRoot(Tab.ME), Route.SettingsPage(SettingsSection.DATA))

    @Test fun goingBackAsksFirstAndDeletingConversationsRemovesTheCopies() = runDesktopComposeUiTest(800, 1700) {
        val app = TestApp(withPlatform = platform); app.profile()
        setContent { AppUnderTest(app, page) }
        val label = "Go back to " + copies[1].atMillis.toLocalMinute()
        waitUntil(timeoutMillis = 10_000) { onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText(label).performScrollTo().performClick()
        waitUntil(timeoutMillis = 5_000) { onAllNodesWithText("kept as another copy", substring = true).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(emptyList(), asked, "nothing happens before the learner confirms")
        onNode(hasText("Go back") and hasClickAction()).performClick()
        waitUntil(timeoutMillis = 5_000) { asked == listOf("copy-1") }

        onNodeWithText("Delete all conversations").performScrollTo().performClick()
        waitUntil(timeoutMillis = 5_000) { onAllNodesWithText("Delete all conversations").fetchSemanticsNodes().size > 1 }
        onNode(hasText("Delete") and hasClickAction()).performClick()
        waitUntil(timeoutMillis = 5_000) { onAllNodesWithText("Copies from before updates").fetchSemanticsNodes().isEmpty() }
    }

    @Test fun withoutCopiesThePageIsAsBefore() = runDesktopComposeUiTest(800, 1700) {
        copies = emptyList()
        val app = TestApp(withPlatform = platform); app.profile()
        setContent { AppUnderTest(app, page) }
        waitUntil(timeoutMillis = 10_000) { onAllNodesWithText("Delete all conversations").fetchSemanticsNodes().isNotEmpty() }
        mainClock.advanceTimeBy(1_000); waitForIdle()
        assertEquals(0, onAllNodesWithText("Copies from before updates").fetchSemanticsNodes().size)
    }
}
