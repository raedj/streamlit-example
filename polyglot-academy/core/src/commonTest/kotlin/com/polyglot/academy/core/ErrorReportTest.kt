package com.polyglot.academy.core

import com.polyglot.academy.core.ai.ErrorReport
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ErrorReportTest {
    // Made-up values shaped like real keys; none of them is a real key.
    private val google = "AIza" + "x".repeat(35)
    private val router = "sk-or-v1-" + "0123456789abcdef".repeat(4)

    @Test
    fun keysAreRemovedFromCopiedErrors() {
        val text = ErrorReport.forClipboard("Gemini", "gemini-2.5-flash",
            "HTTP 400 API_KEY_INVALID for key=$google; Authorization: Bearer $router; ?key=$google&alt=json")
        assertFalse(google in text)
        assertFalse(router in text)
        assertFalse("x".repeat(20) in text)
        assertTrue(text.startsWith("Polyglot Academy · Gemini · gemini-2.5-flash: HTTP 400 API_KEY_INVALID"))
        assertTrue("[removed]" in text)
    }

    @Test
    fun ordinaryMessagesAreKeptAsTheyAre() {
        val msg = "Network: server not found (UnknownHostException, generativelanguage.googleapis.com)"
        assertEquals("Polyglot Academy · Gemini: $msg", ErrorReport.forClipboard("Gemini", null, msg))
        assertEquals("لم ينجح الاختبار: رُفض المفتاح", ErrorReport.redact("لم ينجح الاختبار: رُفض المفتاح"))
    }

    /** UX-15: what Help copies names the versions and languages; a key inside the crash journal is removed. */
    @Test
    fun theSupportReportHasNoKeys() {
        val text = ErrorReport.forSupport("1.2", "Android 15", "ARABIC", "ENGLISH", "IllegalStateException: key=$google Bearer $router")
        assertTrue(text.startsWith("Polyglot Academy 1.2 · Android 15"))
        assertTrue("IllegalStateException" in text)
        assertFalse(google in text)
        assertFalse(router in text)
        assertFalse("\n\n" in ErrorReport.forSupport("1.2", "Android 15", "ARABIC", "ENGLISH", null))
    }
}
