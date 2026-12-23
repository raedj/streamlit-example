package com.polyglot.academy.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.polyglot.academy.ui.navigation.Route
import com.polyglot.academy.ui.navigation.Tab
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * MOT-06 and ENG-19: the platform learns which screen is on top, so debug builds group frame timing by screen,
 * and the tabs carry the tags the benchmark finds them by.
 */
@OptIn(ExperimentalTestApi::class)
class ScreenTimingTest {
    @Test fun theScreenOnTopIsReportedAndTheTabsCanBeFoundByTag() = runDesktopComposeUiTest(400, 800) {
        val app = TestApp(); app.profile()
        val shown = mutableListOf<String>()
        val platform = object : com.polyglot.academy.ui.app.PlatformUi by com.polyglot.academy.ui.platform.DesktopPlatformUi() {
            override fun screenShown(name: String) { shown += name }
        }
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.HOME)), platform) }
        waitUntil(timeoutMillis = 10_000) { shown.isNotEmpty() }
        onNodeWithTag("tab-practice").performClick()
        waitUntil(timeoutMillis = 10_000) { shown.last() == "practice" }
        onNodeWithTag("tab-me").performClick()
        waitUntil(timeoutMillis = 10_000) { shown.last() == "me" }
        assertEquals(listOf("home", "practice", "me"), shown)
    }
}
