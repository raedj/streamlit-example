package com.polyglot.academy.core

import com.polyglot.academy.core.diagnostics.CrashJournal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CrashJournalTest {
    @Test fun entriesNeverCarryKeysAndTheJournalKeepsTheNewest() {
        val key = "sk-" + "a1b2c3d4e5f6g7h8i9j0k1l2"
        val e = CrashJournal.entry(0L, "0.1.0 (7)", "main", fatal = true, trace = "java.lang.IllegalStateException: bad key $key\n\tat x.y(Z.kt:1)")
        assertFalse(key in e)
        assertTrue("crash" in e && "0.1.0 (7)" in e && "1970-01-01" in e && "IllegalStateException" in e)

        val big = "x".repeat(CrashJournal.MAX_CHARS / 3)
        var journal: String? = null
        repeat(5) { i -> journal = CrashJournal.append(journal, "entry$i $big") }
        val j = journal!!
        assertTrue(j.length <= CrashJournal.MAX_CHARS)
        assertTrue("entry4" in j && "entry3" in j)
        assertFalse("entry0" in j)
        assertEquals("only", CrashJournal.append("", "only"))
    }
}
