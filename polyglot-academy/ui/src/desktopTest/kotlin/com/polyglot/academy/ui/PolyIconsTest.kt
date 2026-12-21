package com.polyglot.academy.ui

import androidx.compose.ui.graphics.vector.ImageVector
import com.polyglot.academy.ui.designsystem.PolyIcons
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The app's own icon set (ART-12, ARC-16). */
class PolyIconsTest {
    private val getters = PolyIcons::class.java.methods.filter { it.returnType == ImageVector::class.java }

    @Test fun everyIconDrawsOnTheSameGrid() {
        assertTrue(getters.size > 80, "only ${getters.size} icons found")
        getters.forEach { g ->
            val v = g.invoke(PolyIcons) as ImageVector
            assertEquals("PolyIcons." + g.name.removePrefix("get"), v.name)
            assertEquals(24f to 24f, v.viewportWidth to v.viewportHeight, v.name)
            assertTrue(v.root.iterator().hasNext(), "${v.name} is empty")
        }
    }

    /** Arrows and the like turn round in Arabic. */
    @Test fun directionalIconsAreMirrored() {
        listOf(PolyIcons.ArrowBack, PolyIcons.ArrowForward, PolyIcons.KeyboardArrowRight, PolyIcons.Send).forEach { assertTrue(it.autoMirror, it.name) }
    }

    @Test fun theIconLibraryIsGoneAndNoIconIsUnused() {
        val sources = File("src/commonMain").walkTopDown().filter { it.extension == "kt" && it.name != "PolyIcons.kt" }.associate { it.name to it.readText() }
        assertEquals(emptyList(), sources.filterValues { "compose.material.icons" in it }.keys.toList())
        val all = sources.values.joinToString("\n")
        val used = Regex("""PolyIcons\.(\w+)""").findAll(all).map { it.groupValues[1] }.toSet()
        assertEquals(emptySet(), getters.map { it.name.removePrefix("get") }.toSet() - used)
    }
}
