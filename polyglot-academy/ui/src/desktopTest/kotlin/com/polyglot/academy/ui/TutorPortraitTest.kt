package com.polyglot.academy.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.unit.dp
import com.polyglot.academy.core.tutor.AvatarMood
import com.polyglot.academy.core.tutor.AvatarSpec
import com.polyglot.academy.core.tutor.HairStyle
import com.polyglot.academy.core.tutor.TutorRoster
import com.polyglot.academy.ui.designsystem.PolyglotTheme
import com.polyglot.academy.ui.designsystem.TutorAvatar
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** ART-10: every tutor and hairstyle draws a different portrait whose face, eyes and mouth stay visible. */
@OptIn(ExperimentalTestApi::class)
class TutorPortraitTest {
    private val specs: List<AvatarSpec> = TutorRoster.tutors.map { it.avatar } +
        HairStyle.entries.map { TutorRoster.tutors.first().avatar.copy(hairStyle = it) }

    @Test fun portraitsDifferAndKeepTheFaceClear() = runDesktopComposeUiTest(1000, 1200) {
        val per = 5; val px = 200
        setContent { PolyglotTheme(reducedMotion = true) { Column(Modifier.background(Color.White)) {
            specs.chunked(per).forEach { row -> Row { row.forEach { TutorAvatar(it, "tutor", size = 200.dp, mood = AvatarMood.NEUTRAL) } } }
            Row { AvatarMood.entries.take(per).forEach { TutorAvatar(specs[0], "tutor", size = 200.dp, mood = it) } }
        } } }
        val image = onRoot().captureToImage()
        File("build/screenshots").mkdirs(); ImageIO.write(image.toAwtImage(), "png", File("build/screenshots/tutors.png"))
        val p = image.toPixelMap()
        fun at(i: Int, x: Float, y: Float) = p[(i % per * px + x * px).toInt(), (i / per * px + y * px).toInt()]
        fun near(a: Color, b: Color) = kotlin.math.abs(a.red - b.red) + kotlin.math.abs(a.green - b.green) + kotlin.math.abs(a.blue - b.blue) < 0.06f
        specs.forEachIndexed { i, s ->
            val skin = Color(s.skinTone)
            assertTrue(near(at(i, 0.41f, 0.49f), skin) || s.hairStyle == HairStyle.BALD_BEARD, "$i ${s.hairStyle}: cheek covered")
            assertTrue(near(at(i, 0.5f, 0.38f), skin), "$i ${s.hairStyle}: forehead covered")
            assertTrue(at(i, 0.427f, 0.42f).red < 0.35f, "$i ${s.hairStyle}: eye covered")
            assertTrue((0..30).any { !near(at(i, 0.5f, 0.53f + it / 500f), skin) }, "$i ${s.hairStyle}: no mouth")
        }
        specs.forEachIndexed { i, s -> if (s.hairStyle == HairStyle.HIJAB) assertTrue(near(at(i, 0.705f, 0.505f), Color(s.accentColor)), "an earring over the headscarf") }
        // The owner's decision of 2026-12-23.
        val aisyah = TutorRoster.tutors.indexOfFirst { it.id == "aisyah" }
        assertTrue(near(at(aisyah, 0.5f, 0.2f), Color(specs[aisyah].accentColor)), "Aisyah wears a headscarf")
        val portraits = specs.indices.map { i -> List(400) { k -> at(i, 0.05f + (k % 20) * 0.045f, 0.05f + (k / 20) * 0.045f) } }
        assertEquals(specs.toSet().size, portraits.toSet().size, "two different tutors look the same")
    }
}
