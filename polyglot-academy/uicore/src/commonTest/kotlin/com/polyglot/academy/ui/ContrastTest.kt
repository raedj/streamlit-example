package com.polyglot.academy.ui

import com.polyglot.academy.ui.designsystem.Contrast
import com.polyglot.academy.ui.designsystem.PaletteSpec
import com.polyglot.academy.ui.designsystem.PaletteTokens
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** WCAG 2.1 AA contrast checks for the semantic colour pairs used for text and icons. */
class ContrastTest {
    private fun check(p: PaletteSpec, name: String) {
        val text = listOf("textPrimary" to p.textPrimary, "textSecondary" to p.textSecondary, "textMuted" to p.textMuted)
        val surfaces = listOf("background" to p.background, "card" to p.card, "surface" to p.surface, "surfaceElevated" to p.surfaceElevated)
        for ((tn, t) in text) for ((sn, s) in surfaces) {
            val r = Contrast.ratio(t, s)
            assertTrue(r >= 4.5, "$name $tn on $sn = $r (needs 4.5)")
        }
        val pairs = listOf(
            "onPrimary/primary" to (p.onPrimary to p.primary), "onSecondary/secondary" to (p.onSecondary to p.secondary),
            "onAccent/accent" to (p.onAccent to p.accent), "onPrimaryContainer/primaryContainer" to (p.onPrimaryContainer to p.primaryContainer),
            "onSecondaryContainer/secondaryContainer" to (p.onSecondaryContainer to p.secondaryContainer),
            "primary/card" to (p.primary to p.card), "primary/background" to (p.primary to p.background),
            "error/errorContainer" to (p.error to p.errorContainer), "success/successContainer" to (p.success to p.successContainer),
            "warning/warningContainer" to (p.warning to p.warningContainer), "info/infoContainer" to (p.info to p.infoContainer),
            "textPrimary/errorContainer" to (p.textPrimary to p.errorContainer), "textPrimary/successContainer" to (p.textPrimary to p.successContainer),
            "textPrimary/primaryContainer" to (p.textPrimary to p.primaryContainer), "error/card" to (p.error to p.card), "success/card" to (p.success to p.card),
            // ART-09: the locked-badge text is text, so it needs the full 4.5:1.
            "onDisabled/disabled" to (p.onDisabled to p.disabled),
            // ART-03 / UX-07: anything drawn on a filled semantic colour.
            "onSuccess/success" to (p.onSuccess to p.success), "onWarning/warning" to (p.onWarning to p.warning),
            "onError/error" to (p.onError to p.error), "onInfo/info" to (p.onInfo to p.info),
        )
        for ((n, pr) in pairs) {
            val r = Contrast.ratio(pr.first, pr.second)
            assertTrue(r >= 4.5, "$name $n = $r (needs 4.5)")
        }
        // Icons and graphics need 3:1 (WCAG 1.4.11): neutral icons, hub icons and chart series on every surface.
        val graphics = listOf("iconTint" to p.iconTint, "iconTintMuted" to p.iconTintMuted, "secondary" to p.secondary,
            "accent" to p.accent, "info" to p.info) + p.chartSeries.mapIndexed { i, s -> "chartSeries[$i]" to s }
        for ((gn, g) in graphics) for ((sn, s) in surfaces) {
            val r = Contrast.ratio(g, s)
            assertTrue(r >= 3.0, "$name $gn on $sn = $r (needs 3.0)")
        }
        for ((sn, s) in listOf("background" to p.background, "surface" to p.surface)) {
            val r = Contrast.ratio(p.borderStrong, s)
            assertTrue(r >= 1.8, "$name borderStrong on $sn = $r (needs 1.8)")
        }
        // ART-16: the edge of a card that can be tapped.
        val edge = Contrast.ratio(p.borderStrong, p.card)
        assertTrue(edge >= 2.0, "$name borderStrong on card = $edge (needs 2.0)")
        assertTrue((p.scrim ushr 24) in 0x66..0xCC, "$name scrim should dim, not hide or vanish")
    }

    @Test fun formulaMatchesKnownValues() {
        assertEquals(21.0, Contrast.ratio(0xFF000000, 0xFFFFFFFF), 0.01)
        assertEquals(1.0, Contrast.ratio(0xFF777777, 0xFF777777), 0.001)
    }
    @Test fun lightPaletteMeetsWcagAA() = check(PaletteTokens.Light, "light")
    @Test fun darkPaletteMeetsWcagAA() = check(PaletteTokens.Dark, "dark")
    @Test fun highContrastPalettes() {
        check(PaletteTokens.highContrast(PaletteTokens.Light), "hc-light"); check(PaletteTokens.highContrast(PaletteTokens.Dark), "hc-dark")
        assertTrue(Contrast.ratio(PaletteTokens.highContrast(PaletteTokens.Light).textMuted, 0xFFFFFFFF) > Contrast.ratio(PaletteTokens.Light.textMuted, 0xFFFFFFFF))
    }
}
