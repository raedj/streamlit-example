package com.polyglot.academy.core.diagnostics

import com.polyglot.academy.core.ai.ErrorReport
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/**
 * The text of the local crash journal (ENG-04). The platform keeps it in one small file on the device and
 * never sends it anywhere; the learner can copy it from Settings to paste into a report. Every entry has
 * keys and tokens removed, and the journal keeps only the newest entries that fit in [MAX_CHARS].
 */
object CrashJournal {
    const val MAX_CHARS = 256 * 1024
    const val MAX_TRACE_CHARS = 16_000
    const val SEPARATOR = "\n----\n"

    @OptIn(ExperimentalTime::class)
    fun entry(atMillis: Long, appVersion: String, thread: String, fatal: Boolean, trace: String): String =
        ErrorReport.redact(
            "${Instant.fromEpochMilliseconds(atMillis)} · $appVersion · ${if (fatal) "crash" else "error"} · $thread\n" +
                trace.take(MAX_TRACE_CHARS)
        )

    /** Adds [entry] after [existing], dropping the oldest whole entries until the journal fits. */
    fun append(existing: String?, entry: String): String {
        var parts = (existing?.takeIf { it.isNotBlank() }?.split(SEPARATOR).orEmpty()) + entry
        while (parts.size > 1 && parts.sumOf { it.length } + SEPARATOR.length * (parts.size - 1) > MAX_CHARS) parts = parts.drop(1)
        return parts.joinToString(SEPARATOR).takeLast(MAX_CHARS)
    }
}
