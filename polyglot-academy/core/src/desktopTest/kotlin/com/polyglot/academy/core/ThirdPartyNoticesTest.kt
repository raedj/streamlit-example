package com.polyglot.academy.core

import com.polyglot.academy.core.about.ThirdPartyNotices
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ThirdPartyNoticesTest {
    private val root = generateSequence(File(".").absoluteFile) { it.parentFile }.first { File(it, "gradle/libs.versions.toml").exists() }
    private fun clean(s: String) = s.replace("\r\n", "\n").replace("\u000c", "").trimEnd()

    @Test fun everyDeclaredLibraryHasANotice() {
        // Used only to build or test, so never shipped.
        val notShipped = setOf("junit", "com.android.tools.build")
        val groups = Regex("module = \"([^:\"]+):").findAll(File(root, "gradle/libs.versions.toml").readText()).map { it.groupValues[1] }.toSet()
        assertTrue(groups.size > 5)
        assertEquals(emptySet(), groups.filterNot { it in notShipped || ThirdPartyNotices.coversGroup(it) }.toSet(), "add a notice in ThirdPartyNotices")
        // Libraries that come in through others (androidApp releaseRuntimeClasspath, 2026-12-20).
        listOf("org.slf4j", "org.jspecify", "com.squareup.okhttp3", "com.squareup.okio", "androidx.emoji2", "com.google.guava").forEach { assertTrue(ThirdPartyNotices.coversGroup(it), it) }
    }

    @Test fun theTextsShownAreTheOfficialFilesUnchanged() {
        val files = File(root, "docs/licenses").listFiles()!!.filter { it.extension == "txt" } + File(root, "content/hanzi/ARPHICPL.TXT")
        val shown = ThirdPartyNotices.all.map { clean(it.text) }.toSet()
        files.forEach { f -> assertTrue(clean(f.readText()) in shown, "${f.name} is not shown: run tools/gen_licenses.py and list it in ThirdPartyNotices") }
        assertTrue(ThirdPartyNotices.all.all { it.text.length > 100 })
    }
}
