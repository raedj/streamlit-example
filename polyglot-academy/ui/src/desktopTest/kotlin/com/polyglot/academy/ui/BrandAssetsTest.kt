package com.polyglot.academy.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.vector.PathParser
import com.polyglot.academy.ui.designsystem.PaletteTokens
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The Android launcher icon and widget live in XML, outside the theme: these checks keep them in step with it. */
class BrandAssetsTest {
    private val res = File("../androidApp/src/main/res")

    private fun xml(path: String): Element {
        val f = File(res, path)
        assertTrue(f.isFile, "$path is missing")
        return DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(f).documentElement
    }

    private fun Element.all(tag: String) = getElementsByTagName(tag).let { l -> (0 until l.length).map { l.item(it) as Element } }
    private fun colours(path: String) = xml(path).all("color").associate { it.getAttribute("name") to it.textContent.trim().removePrefix("#").toLong(16) }

    /** ART-07 (and the window colour of ART-06). */
    @Test fun androidColoursAreThePaletteTokens() {
        for ((dir, p) in listOf("values" to PaletteTokens.Light, "values-night" to PaletteTokens.Dark)) {
            val w = colours("$dir/widget.xml")
            assertEquals(mapOf("widget_background" to p.card, "widget_text" to p.textPrimary, "widget_text_secondary" to p.textSecondary, "widget_accent" to p.primary), w, dir)
            assertEquals(p.background, colours("$dir/themes.xml")["polyglot_window_background"], dir)
        }
        assertEquals(PaletteTokens.Light.primary, colours("values/ic_launcher.xml")["ic_launcher_background"])
    }

    /** ART-02: three layers, and nothing of the symbol outside the 66dp circle that every launcher shape keeps. */
    @Test fun theLauncherIconIsAdaptiveAndSafeUnderEveryMask() {
        val icon = xml("mipmap-anydpi-v26/ic_launcher.xml")
        assertEquals("adaptive-icon", icon.tagName)
        listOf("background", "foreground", "monochrome").forEach { assertEquals(1, icon.all(it).size, it) }
        val manifest = File(res, "../AndroidManifest.xml").readText()
        assertTrue("android:icon=\"@mipmap/ic_launcher\"" in manifest)
        for (layer in listOf("foreground", "monochrome")) {
            val g = xml("drawable/ic_launcher_$layer.xml").all("group").single()
            fun n(a: String, default: Float) = g.getAttribute("android:$a").ifEmpty { null }?.toFloat() ?: default
            val farthest = g.all("path").maxOf { p ->
                val m = PathMeasure()
                val path = PathParser().parsePathString(p.getAttribute("android:pathData")).toPath()
                m.setPath(path, false)
                (0..400).maxOf { i ->
                    val at = m.getPosition(m.length * i / 400)
                    val x = (at.x - n("pivotX", 0f)) * n("scaleX", 1f) + n("pivotX", 0f) + n("translateX", 0f)
                    val y = (at.y - n("pivotY", 0f)) * n("scaleY", 1f) + n("pivotY", 0f) + n("translateY", 0f)
                    (Offset(x, y) - Offset(54f, 54f)).getDistance()
                }
            }
            assertTrue(farthest <= 33f, "$layer reaches $farthest dp from the centre (33 at most)")
        }
    }
}
