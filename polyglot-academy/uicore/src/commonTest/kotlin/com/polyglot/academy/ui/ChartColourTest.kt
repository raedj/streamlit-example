package com.polyglot.academy.ui

import com.polyglot.academy.ui.designsystem.PaletteSpec
import com.polyglot.academy.ui.designsystem.PaletteTokens
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** CIEDE2000 distances between chart colours (ART-08): a series must not read as "right" or "wrong", nor as another series. */
class ChartColourTest {
    @Test fun formulaMatchesThePublishedExample() {
        // Pair 1 of Sharma, Wu and Dalal (2005).
        assertEquals(2.0425, distance(Triple(50.0, 2.6772, -79.7751), Triple(50.0, 0.0, -82.7485)), 0.0001)
    }

    @Test fun lightSeriesAreDistinct() = check(PaletteTokens.Light, "light")
    @Test fun darkSeriesAreDistinct() = check(PaletteTokens.Dark, "dark")

    /**
     * The first three series are the brand colours and the last is brown; they keep their values. The two the
     * review found too close to success and error (the fourth and fifth) must be at least 20 away from both.
     */
    private fun check(p: PaletteSpec, name: String) {
        for (i in 3..4) for ((sn, s) in listOf("success" to p.success, "error" to p.error)) {
            val d = distance(lab(p.chartSeries[i]), lab(s))
            assertTrue(d >= 20, "$name chartSeries[$i] is $d from $sn (needs 20)")
        }
        for (i in p.chartSeries.indices) for (j in 0 until i) {
            val d = distance(lab(p.chartSeries[i]), lab(p.chartSeries[j]))
            assertTrue(d >= 15, "$name chartSeries[$i] is $d from chartSeries[$j] (needs 15)")
        }
    }

    private fun lab(argb: Long): Triple<Double, Double, Double> {
        fun ch(shift: Int): Double { val v = ((argb shr shift) and 0xFF) / 255.0; return if (v <= 0.04045) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4) }
        val r = ch(16); val g = ch(8); val b = ch(0)
        fun f(t: Double) = if (t > 216.0 / 24389) t.pow(1.0 / 3) else (24389.0 / 27 * t + 16) / 116
        val x = f((0.4124564 * r + 0.3575761 * g + 0.1804375 * b) / 0.95047)
        val y = f(0.2126729 * r + 0.7151522 * g + 0.0721750 * b)
        val z = f((0.0193339 * r + 0.1191920 * g + 0.9503041 * b) / 1.08883)
        return Triple(116 * y - 16, 500 * (x - y), 200 * (y - z))
    }

    private fun rad(d: Double) = d * PI / 180

    private fun distance(p: Triple<Double, Double, Double>, q: Triple<Double, Double, Double>): Double {
        val c0 = (hypot(p.second, p.third) + hypot(q.second, q.third)) / 2
        val g = 0.5 * (1 - sqrt(c0.pow(7) / (c0.pow(7) + 25.0.pow(7))))
        val a1 = p.second * (1 + g); val a2 = q.second * (1 + g)
        val c1 = hypot(a1, p.third); val c2 = hypot(a2, q.third)
        val h1 = (atan2(p.third, a1) * 180 / PI + 360) % 360; val h2 = (atan2(q.third, a2) * 180 / PI + 360) % 360
        val dh = if (c1 * c2 == 0.0) 0.0 else (h2 - h1 + 540) % 360 - 180
        val dH = 2 * sqrt(c1 * c2) * sin(rad(dh) / 2)
        val l = (p.first + q.first) / 2; val c = (c1 + c2) / 2
        val h = if (abs(h1 - h2) <= 180) (h1 + h2) / 2 else ((h1 + h2 + 360) / 2) % 360
        val t = 1 - 0.17 * cos(rad(h - 30)) + 0.24 * cos(rad(2 * h)) + 0.32 * cos(rad(3 * h + 6)) - 0.20 * cos(rad(4 * h - 63))
        val sl = 1 + 0.015 * (l - 50).pow(2) / sqrt(20 + (l - 50).pow(2)); val sc = 1 + 0.045 * c; val sh = 1 + 0.015 * c * t
        val rt = -2 * sqrt(c.pow(7) / (c.pow(7) + 25.0.pow(7))) * sin(rad(60 * exp(-((h - 275) / 25).pow(2))))
        val x = (q.first - p.first) / sl; val y = (c2 - c1) / sc; val z = dH / sh
        return sqrt(x * x + y * y + z * z + rt * y * z)
    }
}
