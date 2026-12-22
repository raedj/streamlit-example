package com.polyglot.academy.core.service

import com.polyglot.academy.core.repo.LearningStore
import com.polyglot.academy.core.sync.SyncCrypto
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/** Where the optional, secret-free backup file lives (on Android, a file the system backup can copy). */
interface BackupFile {
    suspend fun read(): String?
    /** Writes [json], or deletes the file when it is null. */
    suspend fun write(json: String?)
}

/**
 * When the backup file is written (ENG-09). Before, every start of the process wrote a full export, and the
 * process also starts for the widget, reminders and background sync. Now the file is written only when the
 * learner leaves the app and the data changed since the last file, or when they turn the backup on or off.
 */
class BackupService(private val store: LearningStore, private val file: BackupFile) {
    private var written: String? = null
    private var known = false

    /** The setting as read when the process starts: nothing is exported; a file left after turning it off goes. */
    suspend fun onStart(enabled: Boolean) { if (!enabled) file.write(null) }

    /** The learner turned the backup on or off. */
    suspend fun onSettingChanged(enabled: Boolean) {
        if (enabled) writeIfChanged(force = true) else { file.write(null); written = null; known = true }
    }

    /** The app went to the background: the file is brought up to date if the data changed. */
    suspend fun onAppHidden() {
        if (store.currentSettings().privacy.includeInBackup) writeIfChanged(force = false)
    }

    private suspend fun writeIfChanged(force: Boolean) {
        if (!known) { written = file.read()?.let(::fingerprint); known = true }
        val json = withoutSyncAccount(store.exportJson(includeConversations = false, includeNotes = false))
        val fp = fingerprint(json)
        if (force || fp != written) { file.write(json); written = fp }
    }

    companion object {
        /** The sync server address and user name are personal data and not needed to restore learning (S-6). */
        fun withoutSyncAccount(export: String): String {
            val o = runCatching { Json.parseToJsonElement(export).jsonObject }.getOrNull() ?: return export
            val settings = o["settings"] as? JsonObject ?: return export
            return JsonObject(o + ("settings" to JsonObject(settings - "sync"))).toString()
        }

        /** The export without its time stamp, so the same data gives the same fingerprint. */
        fun fingerprint(export: String): String {
            val o = runCatching { Json.parseToJsonElement(export).jsonObject }.getOrNull() ?: return ""
            return SyncCrypto.sha256(JsonObject(o.filterKeys { it != "exportedAt" }).toString().encodeToByteArray())
                .joinToString("") { (it.toInt() and 0xFF).toString(16).padStart(2, '0') }
        }
    }
}
