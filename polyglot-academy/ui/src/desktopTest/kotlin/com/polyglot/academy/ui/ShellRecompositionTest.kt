package com.polyglot.academy.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.polyglot.academy.ui.designsystem.LocalMotionProbe
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** ARC-04: a setting no screen shows right now is saved without recomposing the app shell. */
@OptIn(ExperimentalTestApi::class)
class ShellRecompositionTest {
    @Test fun savingAnUnseenSettingDoesNotRecomposeTheShell() = runDesktopComposeUiTest(720, 1200) {
        val app = TestApp(); app.profile()
        var shell = 0
        setContent { CompositionLocalProvider(LocalMotionProbe provides { name -> if (name == "shell") shell++ }) { AppUnderTest(app) } }
        waitUntil(timeoutMillis = 10_000) { shell > 0 }
        mainClock.advanceTimeBy(2_000); waitForIdle()
        val before = shell
        for (limit in listOf(20_000L, 50_000L, 100_000L)) {
            runBlocking { app.store.updateSettings { it.copy(cloudBudget = it.cloudBudget.copy(dailyTokenLimit = limit)) } }
            mainClock.advanceTimeBy(500); waitForIdle()
        }
        assertTrue(runBlocking { app.store.currentSettings().cloudBudget.dailyTokenLimit } == 100_000L)
        assertEquals(before, shell, "the shell recomposed ${shell - before} times for three saved limits")
    }
}
