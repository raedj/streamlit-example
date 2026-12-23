package com.polyglot.academy.android

import android.app.Application
import com.polyglot.academy.core.ai.defaultHttpClient
import com.polyglot.academy.core.service.AppEdition
import com.polyglot.academy.core.service.AppServices
import com.polyglot.academy.data.SqlStore
import com.polyglot.academy.data.createAndroidDriver
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Owns the single dependency graph for the process (ADR-004: manual DI). */
class PolyglotApplication : Application() {
    lateinit var services: AppServices
        private set
    lateinit var platform: AndroidPlatformServices
        private set
    lateinit var backup: com.polyglot.academy.core.service.BackupService
        private set
    // A failure in background work is recorded instead of taking the whole process down.
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { _, e -> CrashFiles.record(this, e, fatal = false) })

    override fun onCreate() {
        super.onCreate()
        CrashFiles.install(this)
        // Debug builds log disk or network work on the main thread and leaked resources (NEW-04), so the phone
        // trial shows them in logcat. Log only: nothing crashes because of it, and release builds skip it.
        if (BuildConfig.DEBUG) {
            android.os.StrictMode.setThreadPolicy(android.os.StrictMode.ThreadPolicy.Builder().detectAll().penaltyLog().build())
            android.os.StrictMode.setVmPolicy(android.os.StrictMode.VmPolicy.Builder().detectLeakedClosableObjects().detectActivityLeaks().penaltyLog().build())
        }
        platform = AndroidPlatformServices(this)
        // Copies of audio and video kept for transcription do not outlive the process that picked them.
        java.io.File(cacheDir, "media").deleteRecursively()
        // Before the database is opened, and so before this version changes anything in it (NEW-05).
        val wentBack = UpdateCopies.of(this).beforeOpen()
        val store = SqlStore(createAndroidDriver(this), Dispatchers.IO)
        services = AppServices(store, platform, defaultHttpClient(), edition = if (BuildConfig.TRIAL) AppEdition.TRIAL else AppEdition.FULL)
        // The optional, secret-free backup file (ENG-09): written when the learner leaves the app and the data
        // changed (MainActivity.onStop), or when they turn it on; never just because the process started, which
        // also happens for the widget, reminders and background sync.
        backup = com.polyglot.academy.core.service.BackupService(store, BackupFiles.of(this))
        appScope.launch {
            var first = true
            store.settings.map { it.privacy.includeInBackup }.distinctUntilChanged().collect { enabled ->
                if (first) { first = false; backup.onStart(enabled) } else backup.onSettingChanged(enabled)
            }
        }
        // The alarms follow the reminders of the data that came back.
        if (wentBack) appScope.launch { store.currentSettings().reminders.let { r -> platform.scheduleReminder(r.enabled, r.hour, r.minute, r.days) } }
        // Background sync follows the setting; turning it off or disconnecting cancels the job.
        appScope.launch {
            store.settings.map { it.sync.autoSync to it.sync.autoSyncUnmeteredOnly }.distinctUntilChanged().collect { (on, unmetered) ->
                AutoSyncJob.schedule(this@PolyglotApplication, on, unmetered)
            }
        }
    }
}

/** The crash journal file (ENG-04): in files/diagnostics/, which is outside the backup rules, and never uploaded. */
object CrashFiles {
    private fun file(c: android.content.Context) = java.io.File(java.io.File(c.filesDir, "diagnostics"), "crash-journal.txt")

    @Synchronized
    fun record(c: android.content.Context, e: Throwable, fatal: Boolean) {
        runCatching {
            val f = file(c)
            f.parentFile?.mkdirs()
            val entry = com.polyglot.academy.core.diagnostics.CrashJournal.entry(
                System.currentTimeMillis(), "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", Thread.currentThread().name, fatal, e.stackTraceToString())
            f.writeText(com.polyglot.academy.core.diagnostics.CrashJournal.append(if (f.exists()) f.readText() else null, entry))
        }
    }

    fun read(c: android.content.Context): String? = runCatching { file(c).takeIf { it.exists() }?.readText()?.takeIf { it.isNotBlank() } }.getOrNull()
    fun clear(c: android.content.Context) { file(c).delete() }

    private fun trialFile(c: android.content.Context) = java.io.File(java.io.File(c.filesDir, "diagnostics"), "trial-notes.txt")
    fun readTrialNotes(c: android.content.Context): String? = runCatching { trialFile(c).takeIf { it.exists() }?.readText()?.takeIf { it.isNotBlank() } }.getOrNull()
    @Synchronized
    fun saveTrialNotes(c: android.content.Context, notes: String?) {
        val f = trialFile(c)
        if (notes.isNullOrBlank()) { f.delete(); return }
        f.parentFile?.mkdirs(); f.writeText(notes)
    }

    /** Records a crash, then lets Android handle it as before (the app still closes). */
    fun install(c: android.content.Context) {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e -> record(c, e, fatal = true); previous?.uncaughtException(t, e) }
    }
}

object BackupFiles {
    fun of(context: android.content.Context) = object : com.polyglot.academy.core.service.BackupFile {
        override suspend fun read(): String? = kotlinx.coroutines.withContext(Dispatchers.IO) {
            java.io.File(java.io.File(context.filesDir, "backup"), "learning-data.json").takeIf { it.exists() }?.readText()
        }
        override suspend fun write(json: String?) = kotlinx.coroutines.withContext(Dispatchers.IO) { update(context, json) }
    }

    fun update(context: android.content.Context, json: String?) {
        val dir = java.io.File(context.filesDir, "backup")
        val f = java.io.File(dir, "learning-data.json")
        if (json == null) { f.delete(); return }
        dir.mkdirs(); f.writeText(json)
    }
}
