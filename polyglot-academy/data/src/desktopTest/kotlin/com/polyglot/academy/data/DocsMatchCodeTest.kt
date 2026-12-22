package com.polyglot.academy.data

import com.polyglot.academy.data.db.PolyglotDatabase
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** ARC-15: the schema document and ADR-002 say what the code and the version catalogue say. */
class DocsMatchCodeTest {
    private fun read(path: String) = File("../$path").also { assertTrue(it.isFile, "not found: ${it.absolutePath}") }.readText()

    @Test fun schemaDocumentNamesTheCurrentVersionAndEveryMigration() {
        val doc = read("docs/DATABASE_SCHEMA.md")
        val version = Regex("""# Database Schema \(SQLDelight, version (\d+)\)""").find(doc)?.groupValues?.get(1)?.toLong()
        assertEquals(PolyglotDatabase.Schema.version, version)
        val migrations = File("src/commonMain/sqldelight/migrations").listFiles { f -> f.extension == "sqm" }!!.size
        (1..migrations).forEach { n -> assertTrue("v$n → v${n + 1}" in doc, "migration v$n → v${n + 1} is not described") }
    }

    @Test fun adr002NamesTheVersionsInTheCatalogue() {
        val catalogue = read("gradle/libs.versions.toml")
        fun v(name: String) = Regex("""(?m)^$name = "([^"]+)"""").find(catalogue)!!.groupValues[1]
        val title = read("docs/ARCHITECTURE_DECISIONS.md").lines().first { it.startsWith("## ADR-002") }
        listOf("kotlin", "compose-multiplatform", "agp").forEach { assertTrue(v(it) in title, "ADR-002 title lacks $it ${v(it)}: $title") }
    }
}
