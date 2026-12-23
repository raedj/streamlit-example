package com.polyglot.academy.benchmark

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * ENG-19: records the code run while starting and moving through the main screens. Its output is copied to
 * androidApp/src/main/baseline-prof.txt (benchmark/README.md), which the build puts in the APK.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule val rule = BaselineProfileRule()

    @Test fun generate() = rule.collect(packageName = PACKAGE) {
        pressHome(); startActivityAndWait()
        journeys.forEach { openTab(it); scrollScreen() }
        openTab("home")
    }
}
