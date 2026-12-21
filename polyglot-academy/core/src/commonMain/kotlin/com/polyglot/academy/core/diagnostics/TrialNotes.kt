package com.polyglot.academy.core.diagnostics

import com.polyglot.academy.core.ai.ErrorReport
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/**
 * Notes a tester saves with the trial edition's "There's a problem here" button (NEW-02). Each note records where
 * the tester was and how the screen was set up, so a problem can be reproduced without guessing. The notes stay in
 * one small file on the device, like [CrashJournal]; the tester copies them from Settings to send them. Nothing the
 * learner typed elsewhere in the app is included, only the note itself, with keys and tokens removed.
 */
object TrialNotes {
    const val MAX_NOTE_CHARS = 2_000

    data class Screen(
        /** The navigation stack, outermost first, e.g. "TabRoot(tab=LEARN) > LessonOverview(lessonId=en-a1-01)". */
        val route: String,
        val appVersion: String,
        val platform: String,
        val interfaceLanguage: String,
        val rtl: Boolean,
        val dark: Boolean,
        /** The system font size and the app's own "larger text" setting. */
        val systemFontScale: Float,
        val largerText: Boolean,
        val highContrast: Boolean,
        val reducedMotion: Boolean,
        val widthDp: Int,
        val heightDp: Int,
    )

    @OptIn(ExperimentalTime::class)
    fun entry(atMillis: Long, screen: Screen, note: String): String = with(screen) {
        val flags = listOfNotNull(
            if (rtl) "RTL" else "LTR", if (dark) "dark" else "light", "font ${fmt(systemFontScale)}",
            "larger text".takeIf { largerText }, "high contrast".takeIf { highContrast }, "reduced motion".takeIf { reducedMotion },
        ).joinToString(", ")
        ErrorReport.redact(
            "${Instant.fromEpochMilliseconds(atMillis)} · $appVersion · $platform\n" +
                "screen: $route\n" +
                "display: ${widthDp}x$heightDp dp, $flags, app language $interfaceLanguage\n" +
                "note: ${note.trim().take(MAX_NOTE_CHARS)}"
        )
    }

    /** Adds [entry], keeping the newest notes that fit (same limit as the crash journal). */
    fun append(existing: String?, entry: String): String = CrashJournal.append(existing, entry)

    fun count(notes: String?): Int = notes?.takeIf { it.isNotBlank() }?.split(CrashJournal.SEPARATOR)?.size ?: 0

    private fun fmt(f: Float): String = ((f * 100).toInt() / 100.0).toString()
}
