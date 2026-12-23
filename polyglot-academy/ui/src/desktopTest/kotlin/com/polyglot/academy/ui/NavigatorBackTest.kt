package com.polyglot.academy.ui

import com.polyglot.academy.ui.navigation.Navigator
import com.polyglot.academy.ui.navigation.Route
import com.polyglot.academy.ui.navigation.Tab
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NavigatorBackTest {
    @Test fun backFromAnotherTabGoesHomeAndOnlyHomeLeavesTheApp() {
        val nav = Navigator()
        assertFalse(nav.handlesSystemBack, "Home's root lets Android close the app")
        nav.switchTab(Tab.PRACTICE)
        assertTrue(nav.handlesSystemBack, "back on another tab's root used to close the app")
        nav.systemBack()
        assertEquals(Route.TabRoot(Tab.HOME), nav.current)
        nav.switchTab(Tab.ME)
        nav.push(Route.SettingsPage(com.polyglot.academy.ui.navigation.SettingsSection.ABOUT))
        nav.systemBack()
        assertEquals(Route.TabRoot(Tab.ME), nav.current, "a deeper screen still pops to its tab")
        nav.systemBack()
        assertEquals(Route.TabRoot(Tab.HOME), nav.current)
        assertFalse(nav.handlesSystemBack)
    }
}
