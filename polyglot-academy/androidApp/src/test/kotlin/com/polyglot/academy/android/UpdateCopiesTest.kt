package com.polyglot.academy.android

import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** NEW-05: the data as it was before an update is kept, and can be brought back. */
class UpdateCopiesTest {
    private val root = createTempDirectory("copies").toFile()
    private val db = File(root, "databases/polyglot.db").apply { parentFile!!.mkdirs() }
    private val wal = File(db.path + "-wal")
    private val dir = File(root, "no_backup/before-update")
    private var time = 1_000L
    private fun app(version: Long) = UpdateCopies(db, dir, version) { time }
    private fun data(text: String, log: String? = null) { db.writeText(text); if (log == null) wal.delete() else wal.writeText(log) }

    @AfterTest fun clean() { root.deleteRecursively() }

    @Test fun anUpdateKeepsTheOldDataAndAnOrdinaryStartDoesNot() {
        app(1).beforeOpen(); assertEquals(0, app(1).list().size, "a new installation has nothing to keep")
        data("one", "tail"); app(1).beforeOpen(); assertEquals(0, app(1).list().size, "the same version makes no copy")
        time = 2_000; app(2).beforeOpen(); data("changed by 2")
        app(2).beforeOpen()
        val copy = app(2).list().single()
        assertEquals(1, copy.fromVersion); assertEquals(2_000, copy.atMillis); assertEquals(7, copy.bytes)
        assertEquals("one", File(dir, "${copy.id}/polyglot.db").readText()); assertEquals("tail", File(dir, "${copy.id}/polyglot.db-wal").readText())
    }

    @Test fun dataFromABuildThatKeptNoVersionIsCopiedToo() {
        data("old"); app(5).beforeOpen(); assertEquals(0, app(5).list().single().fromVersion)
    }

    @Test fun goingBackBringsTheOldDataAndCanItselfBeUndone() {
        data("one", "tail"); app(1).beforeOpen(); app(1).deleteAll()
        time = 2_000; app(2).beforeOpen(); data("two", "two's tail"); File(db.path + "-shm").writeText("index")
        time = 3_000; app(2).askToRestore(app(2).list().single().id)
        assertEquals("two", db.readText(), "nothing moves while the app is open")
        assertTrue(app(2).beforeOpen()); assertEquals("one", db.readText()); assertEquals("tail", wal.readText())
        assertFalse(app(2).beforeOpen(), "only once")
        time = 4_000; app(2).askToRestore(app(2).list().first().id); app(2).beforeOpen()
        assertEquals("two", db.readText()); assertEquals("two's tail", wal.readText())
    }

    @Test fun aReturnCutShortIsFinishedAtTheNextStart() {
        data("one"); app(1).beforeOpen(); app(1).deleteAll(); time = 2_000; app(2).beforeOpen(); data("two", "log")
        val old = app(2).list().single().id
        // As if the phone switched off after the present data was saved and while the files were being replaced.
        time = 3_000; File(dir, "restore").writeText("$old\nsaved"); db.writeText("on"); wal.delete()
        assertTrue(app(2).beforeOpen()); assertEquals("one", db.readText())
        assertTrue(app(2).list().none { File(dir, "${it.id}/polyglot.db").readText() == "on" }, "half a file must not be kept as a copy")
    }

    @Test fun onlyTheLastThreeOfThirtyDaysStayAndDeletingRemovesAll() {
        data("x"); for (v in 1L..6L) { time = v * 1_000; app(v).beforeOpen() }
        assertEquals(listOf(5L, 4L, 3L), app(6).list().map { it.fromVersion })
        time += UpdateCopies.MAX_AGE_MILLIS - 500; app(6).beforeOpen(); assertEquals(1, app(6).list().size)
        app(6).deleteAll(); assertTrue(dir.walk().none { it.name == "polyglot.db" })
    }

    @Test fun aCopyThatCannotBeMadeNeverStopsTheApp() {
        data("x"); dir.parentFile!!.mkdirs(); dir.writeText("a file where the folder should be")
        assertFalse(app(2).beforeOpen()); assertEquals("x", db.readText()); assertEquals(0, app(2).list().size)
    }
}
