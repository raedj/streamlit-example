package com.polyglot.academy.android

import com.polyglot.academy.core.service.UpdateCopy
import java.io.File

/**
 * Copies of the database as it was before the app was updated (NEW-05), so a bad update cannot cost the learner
 * their progress. [beforeOpen] runs at every start of the process before anything opens [database]: only then are
 * its files at rest. The copies stay in [dir], which no backup or export reads, and hold no API keys.
 */
class UpdateCopies(
    private val database: File, private val dir: File, private val version: Long, private val now: () -> Long = System::currentTimeMillis,
) {
    private val lastVersion = File(dir, "last-version")
    private val request = File(dir, "restore")

    /** Makes the copy after an update, or carries out a requested return to one. True when the data was put back. */
    fun beforeOpen(): Boolean {
        val restored = runCatching { restoreIfAsked() }.getOrDefault(false)
        val last = runCatching { lastVersion.readText().trim().toLong() }.getOrNull()
        if (last != version) {
            // Without a known last version the data comes from a build that did not keep one: it is copied too.
            if (!restored && database.exists()) runCatching { save(last ?: 0) }
            // Written even when the copy failed (a full phone, say): a later try would copy data already changed.
            runCatching { write(lastVersion, version.toString()) }
        }
        runCatching { prune() }
        return restored
    }

    /** Newest first. */
    fun list(): List<UpdateCopy> = folders().mapNotNull { f ->
        val (from, at) = runCatching { File(f, INFO).readLines().map { it.trim().toLong() } }.getOrNull()?.takeIf { it.size == 2 } ?: return@mapNotNull null
        UpdateCopy(f.name, from, at, parts(File(f, database.name)).sumOf { it.length() })
    }.sortedByDescending { it.atMillis }

    fun deleteAll() { folders().forEach { it.deleteRecursively() }; request.delete() }

    /** The return happens at the next start of the process, which the caller must bring about. */
    fun askToRestore(id: String) { check(list().any { it.id == id }) { "no such copy" }; write(request, id) }

    private fun restoreIfAsked(): Boolean {
        val asked = request.takeIf { it.exists() }?.readText()?.lines() ?: return false
        val source = File(File(dir, asked.first()), database.name)
        if (!source.exists()) { request.delete(); return false }
        // The present data becomes a copy first, so going back can be undone. The second line says that is done: if the
        // phone switches off half way, the next start does not save half-replaced files as if they were the data.
        if (asked.size < 2) { if (database.exists()) save(version); write(request, asked.first() + "\nsaved") }
        parts(database).forEach { it.delete() }
        for (part in parts(source)) copy(part, File(database.path + part.name.removePrefix(source.name)))
        request.delete()
        return true
    }

    private fun save(from: Long) {
        val size = parts(database).sumOf { it.length() }
        check(dir.usableSpaceNear() > size * 2) { "not enough room" }
        val at = generateSequence(now()) { it + 1 }.first { !File(dir, PREFIX + it).exists() }
        val making = File(dir, "making").apply { deleteRecursively(); mkdirs() }
        for (part in parts(database)) copy(part, File(making, part.name))
        write(File(making, INFO), "$from\n$at")
        check(making.renameTo(File(dir, PREFIX + at))) { "copy not finished" }
    }

    private fun prune() {
        val keep = list().filter { now() - it.atMillis <= MAX_AGE_MILLIS }.take(KEEP).map { it.id }.toSet()
        folders().filter { it.name !in keep }.forEach { it.deleteRecursively() }
    }

    /** The file and what SQLite may keep beside it; "-shm" is only an index that SQLite makes again. */
    private fun parts(db: File) = listOf("", "-wal", "-journal").map { File(db.path + it) }.filter { it.exists() }
    private fun folders() = dir.listFiles { f -> f.isDirectory && f.name.startsWith(PREFIX) }.orEmpty().toList()
    private fun copy(from: File, to: File) { from.copyTo(to, overwrite = true); check(to.length() == from.length()) { "copy is not complete" } }
    private fun write(f: File, text: String) {
        f.parentFile?.mkdirs()
        val t = File(f.path + ".new"); t.writeText(text); f.delete(); check(t.renameTo(f)) { "could not write ${f.name}" }
    }
    private fun File.usableSpaceNear() = generateSequence(this) { it.parentFile }.first { it.exists() }.usableSpace

    companion object {
        const val KEEP = 3
        const val MAX_AGE_MILLIS = 30L * 24 * 60 * 60 * 1000
        private const val PREFIX = "copy-"
        private const val INFO = "info"

        fun of(context: android.content.Context) = UpdateCopies(
            context.getDatabasePath(com.polyglot.academy.data.DATABASE_NAME), File(context.noBackupFilesDir, "before-update"), BuildConfig.VERSION_CODE.toLong())
    }
}
