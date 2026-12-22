package com.polyglot.academy.benchmark

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** MOT-06: frame timing while opening and scrolling each of the four main screens (budget: jank <= 5%, P90 <= 12 ms). */
@RunWith(AndroidJUnit4::class)
class FrameBenchmark {
    @get:Rule val rule = MacrobenchmarkRule()

    @Test fun home() = journey("home")
    @Test fun learn() = journey("learn")
    @Test fun practice() = journey("practice")
    @Test fun me() = journey("me")

    private fun journey(tab: String) = rule.measureRepeated(
        packageName = PACKAGE, metrics = listOf(FrameTimingMetric()),
        compilationMode = CompilationMode.Partial(BaselineProfileMode.Require),
        startupMode = StartupMode.WARM, iterations = 5,
        setupBlock = { startActivityAndWait() },
    ) { openTab(tab); scrollScreen() }
}
