package com.polyglot.academy.benchmark

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until

const val PACKAGE = "com.polyglot.academy"

/** Opens a tab by its test tag (the tags are resource ids in the app), and waits until it has settled. */
fun MacrobenchmarkScope.openTab(name: String) {
    val tab = device.wait(Until.findObject(By.res("tab-$name")), 5_000) ?: error("tab-$name not found: finish the setup once on this device")
    tab.click()
    device.waitForIdle()
}

/** Scrolls the screen's main list down and back up, the movement the frame budget is about. */
fun MacrobenchmarkScope.scrollScreen() {
    val w = device.displayWidth; val h = device.displayHeight
    repeat(2) { device.swipe(w / 2, h * 3 / 4, w / 2, h / 4, 20); device.waitForIdle() }
    repeat(2) { device.swipe(w / 2, h / 4, w / 2, h * 3 / 4, 20); device.waitForIdle() }
}

/** The four journeys of MOT-06: home, the lesson list, practice, and the learner's page. */
val journeys = listOf("home", "learn", "practice", "me")
