package com.polyglot.academy.ui

import com.polyglot.academy.ui.i18n.ArabicStrings
import com.polyglot.academy.ui.i18n.EnglishStrings
import com.polyglot.academy.ui.i18n.MotivationRules
import kotlin.test.Test
import kotlin.test.assertTrue

/** ADR-014: no interface text pressures or blames the learner (docs/MOTIVATION_RULES_AR.md). */
class MotivationRulesTest {
    @Test
    fun noInterfaceTextPressuresOrBlamesTheLearner() {
        val hits = EnglishStrings.table.filterValues { MotivationRules.violations(it, arabicText = false).isNotEmpty() }.keys +
            ArabicStrings.table.filterValues { MotivationRules.violations(it, arabicText = true).isNotEmpty() }.keys
        assertTrue(hits.isEmpty(), "Pressure or guilt wording in: $hits")
    }

    @Test
    fun theRulesCatchWhatTheyAreMeantToCatch() {
        listOf("Don't lose your streak!", "Hurry, only 2 hours left", "Your streak will end tonight", "Last chance today").forEach { t ->
            assertTrue(MotivationRules.violations(t, arabicText = false).isNotEmpty(), t)
        }
        listOf("لا تخسر سلسلتك", "فرصة أخيرة اليوم", "ستنقطع سلسلتك").forEach { t -> assertTrue(MotivationRules.violations(t, arabicText = true).isNotEmpty(), t) }
        // Ordinary words that contain the same letters are not caught.
        listOf("الإشعارات", "الأسعار").forEach { t -> assertTrue(MotivationRules.violations(t, arabicText = true).isEmpty(), t) }
    }
}
