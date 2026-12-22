package com.polyglot.academy.data

import com.polyglot.academy.core.model.LanguageCode
import com.polyglot.academy.core.repo.LearningStore
import com.polyglot.academy.core.service.BackupFile
import com.polyglot.academy.core.service.BackupService
import com.polyglot.academy.core.util.FixedTimeSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.TimeZone
import java.io.File
import java.nio.file.Files
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Writes an export of about [megabytes] MB with plain string building, so no JSON tree is made for it. */
internal fun bigExport(megabytes: Int): String = buildString(megabytes * 1_050_000) {
    append("{\"format\":\"$EXPORT_FORMAT\",\"version\":3,\"exportedAt\":1,\"attempts\":[")
    // Arabic and Chinese answers, as a real learner's file has: the text then takes two bytes a character in
    // memory, on the desktop as on Android, where every string does.
    val answer = "جواب المتعلّم كما كتبه، 学生的回答, ".repeat(6)
    var i = 0
    while (length < megabytes * 1_000_000) {
        if (i > 0) append(',')
        append("{\"id\":\"a$i\",\"lessonId\":\"en_l_${i % 40}\",\"exerciseId\":\"e${i % 900}\",\"language\":\"ENGLISH\",\"skill\":\"VOCABULARY\",")
        append("\"difficulty\":3,\"correct\":${i % 3 != 0},\"score\":0.5,\"responseMillis\":4000,\"hintsUsed\":0,\"answeredAtMillis\":${1_793_000_000_000L - i * 60_000L},\"userAnswer\":\"$answer$i\"}")
        i++
    }
    // One broken item: it is skipped and counted, the rest is restored.
    append(",{\"id\":\"broken\"}]}")
}

/** Run in its own JVM with -Xmx320m by the test below: restores the file given as the first argument. */
object RestoreProbe {
    @JvmStatic fun main(args: Array<String>) = runBlocking {
        // Read as the app reads a picked file: the bytes, then one decode.
        val text = File(args[0]).readBytes().decodeToString()
        val report = SqlStore(createJvmDriver(), Dispatchers.IO, TimeZone.UTC).importJson(text)
        println("RESTORED ${report.counts["attempts"]} SKIPPED ${report.skipped}")
    }
}

/** ENG-08 and ENG-09. */
class MemorySafeRestoreTest {
    /**
     * The file alone takes about 200 MB of the heap once read and decoded (Arabic and Chinese text is two bytes a
     * character), the same before and after ENG-08; at 320 MB the old restore ran out of memory and this one does not.
     */
    @Test fun aFortyMegabyteBackupRestoresWithin320MbOfHeap() {
        val file = Files.createTempFile("polyglot-40mb", ".json").toFile()
        try {
            file.writeText(bigExport(40))
            assertTrue(file.length() >= 40_000_000)
            val java = ProcessHandle.current().info().command().get()
            val p = ProcessBuilder(java, "-Xmx320m", "-cp", System.getProperty("java.class.path"), RestoreProbe::class.java.name, file.path)
                .redirectErrorStream(true).start()
            val output = p.inputStream.bufferedReader().readText()
            assertTrue(p.waitFor(5, TimeUnit.MINUTES), "the restore did not end")
            assertEquals(0, p.exitValue(), output.lines().filter { "Error" in it || "Exception" in it }.take(3).joinToString(" | "))
            assertTrue(Regex("RESTORED \\d+ SKIPPED 1").containsMatchIn(output), output.takeLast(500))
        } finally {
            file.delete()
        }
    }

    private class MemoryFile : BackupFile {
        var text: String? = null
        var writes = 0
        override suspend fun read() = text
        override suspend fun write(json: String?) { writes++; text = json }
    }

    private class Counting(private val inner: SqlStore) : LearningStore by inner {
        var exports = 0
        override suspend fun exportJson(includeConversations: Boolean, includeNotes: Boolean, includeActivity: Boolean): String {
            exports++; return inner.exportJson(includeConversations, includeNotes, includeActivity)
        }
    }

    @Test fun theBackupIsWrittenWhenLeavingAfterAChangeNotWhenTheProcessStarts() = runBlocking<Unit> {
        val clock = FixedTimeSource(1_793_000_000_000L)
        val store = Counting(SqlStore(createJvmDriver(), Dispatchers.IO, TimeZone.UTC, clock))
        val file = MemoryFile()
        store.updateSettings { it.copy(privacy = it.privacy.copy(includeInBackup = true)) }
        // A start for the widget, a reminder or background sync exports nothing.
        repeat(3) { BackupService(store, file).onStart(enabled = true) }
        assertEquals(0, store.exports); assertEquals(0, file.writes)

        val backup = BackupService(store, file)
        backup.onAppHidden()
        assertEquals(1, file.writes, "the first time the learner leaves, the file is made")
        clock.current += 60_000
        backup.onAppHidden()
        assertEquals(1, file.writes, "nothing changed, so the file is not written again")
        store.recordAttempt(com.polyglot.academy.core.model.ExerciseAttempt("x1", null, "e1", LanguageCode.ENGLISH, com.polyglot.academy.core.model.Skill.VOCABULARY,
            1, true, 1.0, 1_000, 0, clock.current, "a"))
        backup.onAppHidden()
        assertEquals(2, file.writes, "a change is written")
        // A new process that finds the same file does not write it again.
        BackupService(store, file).onAppHidden()
        assertEquals(2, file.writes)

        backup.onSettingChanged(enabled = false)
        assertEquals(null, file.text, "turning it off deletes the file")
        BackupService(store, file).onStart(enabled = false)
        assertEquals(null, file.text)
    }
}
