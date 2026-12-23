package com.polyglot.academy.data

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.polyglot.academy.core.ai.CloudDay
import com.polyglot.academy.core.model.ContentIssue
import com.polyglot.academy.core.model.LanguageCode
import com.polyglot.academy.core.model.LessonDifficulty
import com.polyglot.academy.core.service.AppServices
import com.polyglot.academy.core.util.FixedTimeSource
import com.polyglot.academy.core.util.SequentialIdGenerator
import com.polyglot.academy.data.db.PolyglotDatabase
import io.ktor.client.HttpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.TimeZone
import java.io.File
import java.nio.file.Files
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** ARC-02: records that grow with use live in their own tables, not in the settings document. */
class ActivityStoreTest {
    private val clock = FixedTimeSource(1_793_000_000_000L)
    private val day = 86_400_000L

    private fun rawSettings(store: SqlStore) = store.db.storeQueries.getValue("settings").executeAsOneOrNull()

    @Test fun countingAScreenOrALiveCallDoesNotRewriteTheSettings() = runBlocking<Unit> {
        val store = SqlStore(createJvmDriver(), Dispatchers.IO, TimeZone.UTC, clock)
        val app = AppServices(store, FakePlatform(), HttpClient(), clock, SequentialIdGenerator())
        app.usage.setEnabled(true)
        val before = rawSettings(store)
        repeat(3) { app.usage.record("screen:Review") }
        app.providers.recordVoice(90)
        assertEquals(before, rawSettings(store), "the settings document was written again")
    }

    @Test fun theSettingsHoldNoGrowingLists() {
        val json = storeJson.encodeToString(com.polyglot.academy.core.model.AppSettings.serializer(), com.polyglot.academy.core.model.AppSettings())
        // Reminder days stay: they are a short fixed set, not a record of use.
        for (key in listOf("contentReports", "lessonFeedback", "estimatedTokens")) assertFalse(key in json, "$key is still in the settings")
    }

    /** The settings a version 4 database holds, with every kind of list filled. */
    private val oldSettings = """{"theme":"DARK","contentReports":[{"id":"r1","language":"ENGLISH","itemId":"en_w_the","itemText":"the","issue":"TRANSLATION","note":"n","createdAtMillis":5}],
        "lessonFeedback":[{"lessonId":"en_l_cafe","language":"ENGLISH","difficulty":"HARD","score":0.5,"note":"fast","createdAtMillis":7}],
        "usageLog":{"enabled":true,"startedAtMillis":1,"days":{"2026-12-20":{"screen:Review":4,"app_open":2},"2026-12-21":{"screen:HOME":1}}},
        "cloudBudget":{"dailyTokenLimit":5000,"days":{"2026-12-21":{"tokens":300,"estimatedTokens":20,"requests":3,"voiceSeconds":60}}}}"""

    private suspend fun assertMoved(store: SqlStore) {
        assertEquals(listOf("r1"), store.contentReports.first().map { it.id })
        assertEquals(ContentIssue.TRANSLATION, store.contentReports.first().single().issue)
        store.lessonFeedback.first().single().let { assertEquals("en_l_cafe", it.lessonId); assertEquals(LessonDifficulty.HARD, it.difficulty); assertEquals("fast", it.note) }
        assertEquals(mapOf("2026-12-20" to mapOf("app_open" to 2, "screen:Review" to 4), "2026-12-21" to mapOf("screen:HOME" to 1)), store.usageDays.first())
        assertEquals(mapOf("2026-12-21" to CloudDay(300, 20, 3, 60)), store.cloudDays.first())
        // What stays a setting is kept.
        store.currentSettings().let { assertEquals(com.polyglot.academy.core.model.ThemeMode.DARK, it.theme); assertEquals(5000L, it.cloudBudget.dailyTokenLimit); assertTrue(it.usageLog.enabled) }
    }

    @Test fun upgradingFromVersion4MovesEveryListOutOfTheSettings() = runBlocking<Unit> {
        val snapshot = File("src/commonMain/sqldelight/databases/4.db")
        assertTrue(snapshot.exists(), "missing v4 schema snapshot")
        val tmp = Files.createTempFile("polyglot-v4", ".db").toFile()
        snapshot.copyTo(tmp, overwrite = true)
        val url = "jdbc:sqlite:${tmp.absolutePath}"
        JdbcSqliteDriver(url, Properties()).use { raw ->
            raw.execute(null, "INSERT INTO kv_store(key, value) VALUES ('settings', ?)", 1) { bindString(0, oldSettings) }
            raw.execute(null, "PRAGMA user_version = 4", 0)
        }
        val driver = JdbcSqliteDriver(url, Properties(), PolyglotDatabase.Schema)
        val store = SqlStore(driver, Dispatchers.IO, TimeZone.UTC, clock)
        assertMoved(store)
        val raw = rawSettings(store)!!
        for (key in listOf("contentReports", "lessonFeedback", "2026-12-2", "estimatedTokens")) assertFalse(key in raw, "$key was left in the settings")
        // The new index on review history is there.
        val indexes = driver.executeQuery(null, "SELECT name FROM sqlite_master WHERE type = 'index'", { c ->
            val names = mutableListOf<String>(); while (c.next().value) names += c.getString(0)!!; app.cash.sqldelight.db.QueryResult.Value(names) }, 0).value
        assertTrue("review_log_lang_time" in indexes)
        // A second start finds nothing to move and changes nothing.
        val again = SqlStore(driver, Dispatchers.IO, TimeZone.UTC, clock)
        assertMoved(again)
        driver.close()
        tmp.delete()
    }

    @Test fun aVersion2BackupStillRestoresAndAVersion3OneKeepsTheRecords() = runBlocking<Unit> {
        val store = SqlStore(createJvmDriver(), Dispatchers.IO, TimeZone.UTC, clock)
        val v2 = """{"format":"$EXPORT_FORMAT","version":2,"settings":$oldSettings}"""
        assertEquals(2, store.importJson(v2).formatVersion)
        assertMoved(store)

        val v3 = store.exportJson(includeConversations = true, includeNotes = true)
        assertTrue("\"version\":3" in v3)
        val other = SqlStore(createJvmDriver(), Dispatchers.IO, TimeZone.UTC, clock)
        other.importJson(v3)
        assertMoved(other)

        // A sync copy leaves them out: they belong to the device, like its settings.
        val sync = store.exportJson(includeConversations = true, includeNotes = true, includeActivity = false)
        assertFalse("contentReports" in sync || "cloudDays" in sync || "usageDays" in sync)
        val third = SqlStore(createJvmDriver(), Dispatchers.IO, TimeZone.UTC, clock)
        third.updateCloudDay("2026-12-22", 31) { CloudDay(tokens = 9) }
        third.importJson(sync)
        assertEquals(mapOf("2026-12-22" to CloudDay(tokens = 9)), third.cloudDays.first(), "a sync copy does not replace this device's records")
    }

    @Test fun onlyTheNewestRecordsAreKept() = runBlocking<Unit> {
        val store = SqlStore(createJvmDriver(), Dispatchers.IO, TimeZone.UTC, clock)
        for (d in 1..40) store.updateCloudDay("2026-11-${d.toString().padStart(2, '0')}".let { if (d > 30) "2026-12-${(d - 30).toString().padStart(2, '0')}" else it }, 31) { it.copy(requests = it.requests + 1) }
        val days = store.cloudDays.first()
        assertEquals(31, days.size)
        assertTrue("2026-11-01" !in days && "2026-12-10" in days)
        for (d in 1..5) store.countUsage("2026-12-0$d", "app_open", 3)
        assertEquals(listOf("2026-12-03", "2026-12-04", "2026-12-05"), store.usageDays.first().keys.sorted())
        val app = AppServices(store, FakePlatform(), HttpClient(), clock, SequentialIdGenerator())
        repeat(3) { clock.current += day; app.lessonFeedback.rate("l$it", LanguageCode.ENGLISH, LessonDifficulty.EASY, 1.0) }
        app.lessonFeedback.note("l1", "kept")
        assertEquals(listOf("l0", "l1", "l2"), app.lessonFeedback.all().map { it.lessonId })
        assertEquals("kept", app.lessonFeedback.all()[1].note)
    }
}
