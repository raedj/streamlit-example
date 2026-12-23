package com.polyglot.academy.core

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/** ARC-10: generated learning data lives in :content, so :core holds only code a person writes and reads. */
class ModuleBoundaryTest {
    @Test fun coreHoldsNoGeneratedWordListsOrStrokeData() {
        val src = File("src/commonMain/kotlin")
        assertTrue(src.isDirectory, "core sources not found from ${File(".").absolutePath}")
        val generated = src.walkTopDown().filter { it.extension == "kt" }
            .filter { f -> f.bufferedReader().use { it.readLine().orEmpty() }.let { "tools/gen_wordlists.py" in it || "tools/gen_strokes.py" in it || "tools/gen_pictures.py" in it } }
            .map { it.path }.toList()
        assertTrue(generated.isEmpty(), "generated data in :core: ${generated.take(3)}")
        val large = src.walkTopDown().filter { it.isFile && it.length() > 1_000_000 }.map { it.path }.toList()
        assertTrue(large.isEmpty(), "source files over 1 MB in :core: $large")
    }
}
