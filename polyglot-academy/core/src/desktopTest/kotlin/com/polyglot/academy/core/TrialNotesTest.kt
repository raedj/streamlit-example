package com.polyglot.academy.core

import com.polyglot.academy.core.diagnostics.CrashJournal
import com.polyglot.academy.core.diagnostics.TrialNotes
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TrialNotesTest {
    private val screen = TrialNotes.Screen(
        route = "TabRoot(tab=LEARN) > LessonOverview(lessonId=en-a1-01)", appVersion = "1.0 (42)", platform = "Android 15",
        interfaceLanguage = "ar", rtl = true, dark = true, systemFontScale = 1.3f, largerText = false, highContrast = false,
        reducedMotion = true, widthDp = 411, heightDp = 891,
    )

    @Test fun aNoteSaysWhereTheTesterWasAndHowTheScreenWasSetUp() {
        val e = TrialNotes.entry(0, screen, "  the button text is cut off  ")
        assertTrue("1970-01-01T00:00:00Z · 1.0 (42) · Android 15" in e)
        assertTrue("screen: TabRoot(tab=LEARN) > LessonOverview(lessonId=en-a1-01)" in e)
        assertTrue("display: 411x891 dp, RTL, dark, font 1.3, reduced motion, app language ar" in e)
        assertTrue(e.endsWith("note: the button text is cut off"))
        assertFalse("high contrast" in e)
    }

    @Test fun keysTypedIntoANoteAreRemovedAndLongNotesAreCut() {
        val key = "sk-" + "ant-api03-" + "a".repeat(40)
        val e = TrialNotes.entry(0, screen, "my key $key " + "x".repeat(5_000))
        assertFalse(key in e)
        assertTrue(e.length < TrialNotes.MAX_NOTE_CHARS + 400)
    }

    @Test fun notesAreCountedAndTheOldestGoFirstWhenFull() {
        assertEquals(0, TrialNotes.count(null)); assertEquals(0, TrialNotes.count(" "))
        var notes: String? = null
        repeat(3) { notes = TrialNotes.append(notes, TrialNotes.entry(it * 1000L, screen, "note $it")) }
        assertEquals(3, TrialNotes.count(notes))
        val big = TrialNotes.entry(0, screen, "the text is cut off. ".repeat(100))
        repeat(200) { notes = TrialNotes.append(notes, big) }
        assertTrue(notes!!.length <= CrashJournal.MAX_CHARS)
        assertFalse("note 0" in notes!!)
    }
}
