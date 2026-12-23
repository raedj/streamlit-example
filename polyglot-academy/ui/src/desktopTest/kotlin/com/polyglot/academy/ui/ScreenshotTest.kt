package com.polyglot.academy.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import com.polyglot.academy.core.model.LanguageCode
import com.polyglot.academy.core.model.ThemeMode
import com.polyglot.academy.ui.app.NoopPlatformUi
import com.polyglot.academy.ui.app.PolyglotApp
import com.polyglot.academy.ui.navigation.Route
import com.polyglot.academy.ui.navigation.Tab
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Screenshot set for visual review (NEW-01). Nobody looks at the app on a phone before each build, so this renders
 * the main screens in light and dark, Arabic (right to left) and English, at text sizes 1.0 and 1.3, and saves
 * PNG files in ui/build/screenshots/ for a person or a vision model to check (clipped text, overlaps, contrast).
 *
 * It takes a few minutes, so it runs only when the environment variable POLYGLOT_SCREENSHOTS=1 is set:
 *   POLYGLOT_SCREENSHOTS=1 ./gradlew :ui:desktopTest --tests '*ScreenshotTest*'
 * Each image must not be blank; what it shows still needs a look. Desktop rendering is not a phone.
 */
@OptIn(ExperimentalTestApi::class)
class ScreenshotTest {
    private val screens: List<Pair<String, List<Route>>> = listOf(
        "home" to listOf(Route.TabRoot(Tab.HOME)),
        "learn" to listOf(Route.TabRoot(Tab.LEARN)),
        "practice" to listOf(Route.TabRoot(Tab.PRACTICE)),
        "tutors" to listOf(Route.TabRoot(Tab.TUTORS)),
        "me" to listOf(Route.TabRoot(Tab.ME)),
        "progress" to listOf(Route.TabRoot(Tab.ME), Route.Progress),
        "review" to listOf(Route.TabRoot(Tab.HOME), Route.Review),
        "settings" to listOf(Route.TabRoot(Tab.ME), Route.Settings),
    )

    @Test fun mainScreensInBothThemesDirectionsAndTextSizes() {
        if (System.getenv("POLYGLOT_SCREENSHOTS") != "1") return
        val out = File("build/screenshots").apply { mkdirs() }
        val blank = mutableListOf<String>()
        for ((name, stack) in screens) for (theme in listOf(ThemeMode.LIGHT, ThemeMode.DARK))
            for (ui in listOf(LanguageCode.ARABIC, LanguageCode.ENGLISH)) for (scale in listOf(1.0f, 1.3f)) {
                val file = "$name-${theme.name.lowercase()}-${if (ui == LanguageCode.ARABIC) "ar-rtl" else "en-ltr"}-x$scale.png"
                runDesktopComposeUiTest(720, 1560) {
                    val app = TestApp(); app.profile(ui = ui, theme = theme); app.seedActivity()
                    setContent { CompositionLocalProvider(LocalDensity provides Density(2f, scale)) { PolyglotApp(app.services, NoopPlatformUi, stack) } }
                    // Screens load from the database first (a grey placeholder shows meanwhile): wait until the screen
                    // has content and has not changed for a full second.
                    var last = -1; var since = System.currentTimeMillis()
                    waitUntil(timeoutMillis = 20_000) {
                        val n = onAllNodes(isRoot().not(), useUnmergedTree = true).fetchSemanticsNodes().size
                        if (n != last) { last = n; since = System.currentTimeMillis() }
                        n > 8 && System.currentTimeMillis() - since >= 1_000
                    }
                    waitForIdle()
                    val img = onRoot().captureToImage().toAwtImage()
                    ImageIO.write(img, "png", File(out, file))
                    val first = img.getRGB(0, 0)
                    if ((0 until img.width step 7).all { x -> (0 until img.height step 7).all { y -> img.getRGB(x, y) == first } }) blank += file
                }
            }
        assertTrue(blank.isEmpty(), "blank screenshots: $blank")
    }
}
