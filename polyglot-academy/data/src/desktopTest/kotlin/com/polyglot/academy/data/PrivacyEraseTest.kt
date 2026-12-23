package com.polyglot.academy.data

import com.polyglot.academy.core.model.Conversation
import com.polyglot.academy.core.model.LanguageCode
import com.polyglot.academy.core.model.Note
import com.polyglot.academy.core.service.AppServices
import com.polyglot.academy.core.service.BackupFile
import com.polyglot.academy.core.service.BackupService
import com.polyglot.academy.core.service.PlatformServices
import com.polyglot.academy.core.util.FixedTimeSource
import com.polyglot.academy.core.util.SequentialIdGenerator
import io.ktor.client.HttpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.TimeZone
import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** ENG-18 (S-3, S-6): "delete everything" leaves nothing readable behind, and the backup file holds no sync account. */
class PrivacyEraseTest {
    private val clock = FixedTimeSource(1_761_300_000_000L)

    private fun containsText(f: File, text: String): Boolean {
        val needle = text.toByteArray(Charsets.UTF_8)
        val hay = (listOf(f) + listOf("-wal", "-journal").map { File(f.path + it) }).filter { it.exists() }.map { it.readBytes() }
        return hay.any { b -> (0..b.size - needle.size).any { i -> needle.indices.all { b[i + it] == needle[it] } } }
    }

    @Test fun deletedTextIsGoneFromTheDatabaseFile() = runBlocking {
        val file = File.createTempFile("erase", ".db").apply { delete(); deleteOnExit() }
        val store = SqlStore(createJvmDriver("jdbc:sqlite:${file.path.replace('\\', '/')}"), Dispatchers.IO, TimeZone.UTC, clock)
        val secret = "MARKER-7731 حديث خاص جدًا"
        store.upsertConversation(Conversation("c1", LanguageCode.ENGLISH, "emma", null, 1L, summary = secret))
        store.upsertNote(Note("n1", null, "title", "$secret in a note", 1L, 1L))
        assertTrue(containsText(file, "MARKER-7731"), "the text must be in the file before the delete")
        var backupDeleted = false
        val platform = object : PlatformServices by FakePlatform() {
            override suspend fun deleteBackupCopy() { backupDeleted = true }
        }
        AppServices(store, platform, HttpClient(), clock, SequentialIdGenerator()).deleteEverything()
        assertFalse(containsText(file, "MARKER-7731"), "deleted text is still readable in the database file")
        assertTrue(backupDeleted, "the backup copy of the learning data must go too")
    }

    /** NEW-05: the copies made before updates hold the same text, so every deletion takes them along. */
    @Test fun everyDeletionAlsoRemovesTheCopiesFromBeforeUpdates() = runBlocking {
        var removed = 0
        val platform = object : PlatformServices by FakePlatform() { override suspend fun deleteUpdateCopies() { removed++ } }
        val app = AppServices(SqlStore(createJvmDriver(), Dispatchers.IO, TimeZone.UTC, clock), platform, HttpClient(), clock, SequentialIdGenerator())
        app.deleteConversations(); app.deleteImportedMaterials(); app.deleteEverything()
        kotlin.test.assertEquals(3, removed)
    }

    @Test fun theBackupFileHasNoSyncAccount() = runBlocking {
        val store = SqlStore(createJvmDriver(), Dispatchers.IO, TimeZone.UTC, clock)
        store.updateSettings { it.copy(sync = it.sync.copy(serverUrl = "https://dav.example.org/remote.php", username = "learner-4417"),
            privacy = it.privacy.copy(includeInBackup = true)) }
        var written: String? = null
        val file = object : BackupFile {
            override suspend fun read() = written
            override suspend fun write(json: String?) { written = json }
        }
        BackupService(store, file).onSettingChanged(true)
        val json = checkNotNull(written)
        assertFalse("dav.example.org" in json || "learner-4417" in json, "sync account in the backup file")
        assertTrue("\"settings\"" in json, "the rest of the settings stay")
    }
}
