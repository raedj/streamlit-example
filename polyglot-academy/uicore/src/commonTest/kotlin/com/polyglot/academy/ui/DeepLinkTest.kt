package com.polyglot.academy.ui

import com.polyglot.academy.ui.navigation.DeepLink
import com.polyglot.academy.ui.navigation.Route
import com.polyglot.academy.ui.navigation.Tab
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Notifications and the widget open the study itself in one tap (ADVISORY_BOARD REC-019). */
class DeepLinkTest {
    @Test
    fun dueReviewsComeFirstThenTheNextLessonOtherwiseHome() {
        assertEquals(DeepLink.REVIEW, DeepLink.forStudy(3, "en_l_greetings"))
        assertEquals(DeepLink.lesson("en_l_greetings"), DeepLink.forStudy(0, "en_l_greetings"))
        assertNull(DeepLink.forStudy(0, null))
    }

    @Test
    fun linksOpenOnTopOfTheHomeScreen() {
        val home = Route.TabRoot(Tab.HOME)
        assertEquals(listOf(home, Route.Review), DeepLink.stack(DeepLink.REVIEW))
        assertEquals(listOf(home, Route.LessonPlayer("en_l_greetings")), DeepLink.stack(DeepLink.lesson("en_l_greetings")))
        assertNull(DeepLink.stack(null))
        assertNull(DeepLink.stack("lesson:"))
        assertNull(DeepLink.stack("something else"))
    }
}
