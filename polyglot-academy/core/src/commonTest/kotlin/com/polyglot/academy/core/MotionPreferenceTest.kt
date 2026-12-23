package com.polyglot.academy.core

import com.polyglot.academy.core.model.AccessibilitySettings
import com.polyglot.academy.core.model.MotionPreference
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** MOT-04: as the phone says, unless the learner chose; the old switch still counts. */
class MotionPreferenceTest {
    @Test fun followsThePhoneUntilChosen() {
        val a = AccessibilitySettings()
        assertEquals(MotionPreference.SYSTEM, a.motionPreference)
        assertTrue(a.reducesMotion(systemReduces = true))
        assertFalse(a.reducesMotion(systemReduces = false))
        assertFalse(a.withMotion(MotionPreference.FULL).reducesMotion(systemReduces = true))
        assertTrue(a.withMotion(MotionPreference.REDUCED).reducesMotion(systemReduces = false))
    }

    @Test fun settingsSavedBeforeTheChoiceKeepTheirSwitch() {
        val json = Json { ignoreUnknownKeys = true }
        val old = json.decodeFromString(AccessibilitySettings.serializer(), """{"reducedMotion":true,"largerText":false}""")
        assertEquals(MotionPreference.REDUCED, old.motionPreference)
        assertTrue(old.reducesMotion(systemReduces = false))
        assertEquals(MotionPreference.SYSTEM, json.decodeFromString(AccessibilitySettings.serializer(), "{}").motionPreference)
        // Choosing "as the phone" after the old switch was on turns the switch off too.
        assertEquals(MotionPreference.SYSTEM, old.withMotion(MotionPreference.SYSTEM).motionPreference)
    }
}
