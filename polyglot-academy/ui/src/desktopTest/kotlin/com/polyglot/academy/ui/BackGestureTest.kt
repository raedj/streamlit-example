package com.polyglot.academy.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.polyglot.academy.ui.app.LocalBackGestureProbe
import com.polyglot.academy.ui.navigation.Route
import com.polyglot.academy.ui.navigation.SettingsSection
import com.polyglot.academy.ui.navigation.Tab
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.consumeAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** MOT-15: Android's back gesture shows the screen it leads to, returns when given up, and goes back when finished. */
@OptIn(ExperimentalTestApi::class)
class BackGestureTest {
    private var handler: (suspend (Flow<Float>) -> Unit)? = null

    private fun ComposeUiTest.open(reduced: Boolean): Pair<() -> Int, () -> Int> {
        val app = TestApp(); app.profile()
        runBlocking { app.store.updateSettings { it.copy(accessibility = it.accessibility.copy(reducedMotion = reduced)) } }
        setContent {
            CompositionLocalProvider(LocalBackGestureProbe provides { handler = it }) {
                AppUnderTest(app, listOf(Route.TabRoot(Tab.ME), Route.SettingsPage(SettingsSection.ABOUT)))
            }
        }
        // Text that only each of the two screens has.
        val about = { onAllNodesWithText("Running on:", substring = true).fetchSemanticsNodes().size }
        val me = { onAllNodesWithText("Laila").fetchSemanticsNodes().size }
        waitUntil(timeoutMillis = 10_000) { about() > 0 }
        settle()
        assertEquals(0, me(), "only the open screen is composed before the gesture")
        return about to me
    }

    private fun ComposeUiTest.settle() { mainClock.advanceTimeBy(3_000); waitForIdle() }

    @Test fun theGestureShowsThePreviousScreenAndCanBeGivenUp() = runDesktopComposeUiTest(720, 1200) {
        val (about, me) = open(reduced = false)
        val finger = Channel<Float>(Channel.UNLIMITED)
        val scope = CoroutineScope(Dispatchers.Main)
        val gesture = scope.launch { assertNotNull(handler)(finger.consumeAsFlow()) }
        listOf(0.1f, 0.3f, 0.5f).forEach { finger.trySend(it); mainClock.advanceTimeBy(32); waitForIdle() }
        waitUntil(timeoutMillis = 5_000) { me() > 0 }
        assertTrue(about() > 0, "the open screen stays until the finger lets go")
        gesture.cancel(); settle()
        waitUntil(timeoutMillis = 5_000) { me() == 0 }
        assertTrue(about() > 0, "giving up keeps the open screen")

        val again = Channel<Float>(Channel.UNLIMITED)
        scope.launch { assertNotNull(handler)(again.consumeAsFlow()) }
        listOf(0.2f, 0.6f).forEach { again.trySend(it); mainClock.advanceTimeBy(32); waitForIdle() }
        again.close(); settle()
        waitUntil(timeoutMillis = 5_000) { about() == 0 }
        assertTrue(me() > 0, "finishing the gesture goes back")
    }

    @Test fun theScreenFollowsTheFingerInBothDirections() = listOf(0.5f to 1, -0.5f to -1).forEach { (progress, way) ->
        runDesktopComposeUiTest(720, 1200) {
            open(reduced = false)
            fun left() = onAllNodesWithText("Running on:", substring = true).fetchSemanticsNodes().first().positionInRoot.x
            val before = left()
            val finger = Channel<Float>(Channel.UNLIMITED)
            CoroutineScope(Dispatchers.Main).launch { assertNotNull(handler)(finger.consumeAsFlow()) }
            listOf(progress / 5, progress).forEach { finger.trySend(it); mainClock.advanceTimeBy(32); waitForIdle() }
            waitUntil(timeoutMillis = 5_000) { (left() - before) * way > 50 }
            finger.close(); settle()
        }
    }

    @Test fun reducedMotionGoesBackWithoutAPreview() = runDesktopComposeUiTest(720, 1200) {
        val (about, me) = open(reduced = true)
        val finger = Channel<Float>(Channel.UNLIMITED)
        CoroutineScope(Dispatchers.Main).launch { assertNotNull(handler)(finger.consumeAsFlow()) }
        finger.trySend(0.5f); mainClock.advanceTimeBy(100); waitForIdle()
        assertEquals(0, me(), "no movement with reduced motion")
        finger.close(); settle()
        waitUntil(timeoutMillis = 5_000) { about() == 0 && me() > 0 }
    }
}
