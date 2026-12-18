package com.polyglot.academy.ui

import com.polyglot.academy.ui.i18n.MotivationRules
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/** ADR-014: the Android reminder texts follow the same rules as the interface (docs/MOTIVATION_RULES_AR.md). */
class ReminderTextRulesTest {
    @Test
    fun reminderNotificationsDoNotPressureOrBlame() {
        val res = File("../androidApp/src/main/res")
        assertTrue(res.isDirectory, "Android resources not found from ${File(".").absolutePath}")
        val en = File(res, "values/strings.xml").readText()
        val ar = File(res, "values-ar/strings.xml").readText()
        assertTrue("reminder_body" in en && "reminder_body" in ar)
        val hits = MotivationRules.violations(en, arabicText = false) + MotivationRules.violations(ar, arabicText = true)
        assertTrue(hits.isEmpty(), "Pressure or guilt wording in reminders: $hits")
    }
}
