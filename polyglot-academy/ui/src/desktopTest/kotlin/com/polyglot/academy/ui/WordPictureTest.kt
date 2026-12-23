package com.polyglot.academy.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import com.polyglot.academy.core.model.LanguageCode
import com.polyglot.academy.core.model.ThemeMode
import com.polyglot.academy.core.wordlist.WordLists
import com.polyglot.academy.core.wordlist.WordPictures
import com.polyglot.academy.ui.designsystem.PolyglotTheme
import com.polyglot.academy.ui.designsystem.WORD_PICTURE_TAG
import com.polyglot.academy.ui.designsystem.WordPicture
import com.polyglot.academy.ui.navigation.Route
import com.polyglot.academy.ui.navigation.Tab
import kotlinx.coroutines.runBlocking
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** ART-13: the pictures draw, differ from each other, and appear where a word is taught, never where they would give an answer away. */
@OptIn(ExperimentalTestApi::class)
class WordPictureTest {
    private fun ComposeUiTest.pictures() = onAllNodesWithTag(WORD_PICTURE_TAG, useUnmergedTree = true).fetchSemanticsNodes().size
    private fun ComposeUiTest.waitFor(text: String) = waitUntil(text, timeoutMillis = 15_000) { onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }
    private fun ComposeUiTest.shot(name: String) { File("build/screenshots").mkdirs(); ImageIO.write(onRoot().captureToImage().toAwtImage(), "png", File("build/screenshots/$name.png")) }

    @Test fun everyPictureDrawsAndDiffers() = runDesktopComposeUiTest(1280, 1120) {
        val per = 16; val px = 80
        val ids = WordPictures.names.map { n -> WordPictures.wordIds.first { WordPictures.nameOf(it) == n } }
        setContent { PolyglotTheme(reducedMotion = true) { Column(Modifier.background(Color.Black)) {
            ids.chunked(per).forEach { row -> Row { row.forEach { WordPicture(it, size = 80.dp) } } }
        } } }
        shot("word-pictures")
        val p = onRoot().captureToImage().toPixelMap()
        val tile = Color(WordPictures.colour('T'))
        val drawn = ids.indices.map { i -> List(1600) { k -> p[i % per * px + k % 40 * 2, i / per * px + k / 40 * 2] } }
        drawn.forEachIndexed { i, d -> assertTrue(d.count { it != tile && it != Color.Black } > 200, "${ids[i]} is nearly empty") }
        assertEquals(ids.size, drawn.toSet().size, "two pictures look the same")
    }

    @Test fun aWordsPageShowsItsPicture() {
        listOf(LanguageCode.ENGLISH to "en_w_apple", LanguageCode.MANDARIN to "zh_w_pingguo", LanguageCode.MALAY to "ms_w_epal").forEach { (lang, id) ->
            runDesktopComposeUiTest(720, 1560) {
                val app = TestApp(); app.profile(learn = lang, theme = if (lang == LanguageCode.MALAY) ThemeMode.DARK else ThemeMode.LIGHT)
                setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.PRACTICE), Route.WordDetail(id))) }
                waitFor("Meaning")
                assertEquals(1, pictures(), id); shot("word-picture-${lang.tag}")
            }
        }
        runDesktopComposeUiTest(720, 1560) {
            val app = TestApp(); app.profile()
            setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.PRACTICE), Route.WordDetail("en_w_idea"))) }
            waitFor("Meaning")
            assertEquals(0, pictures(), "an idea has no picture")
        }
    }

    @Test fun theWordListShowsSmallPictures() = runDesktopComposeUiTest(720, 1560) {
        val app = TestApp(); app.profile()
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.PRACTICE), Route.WordLevel(1))) }
        waitFor("Search")
        onNodeWithText("Search", substring = true).performScrollTo().performTextInput("coffee")
        mainClock.advanceTimeBy(1_000); waitForIdle(); shot("word-picture-list")
        assertEquals(1, pictures())
    }

    /** The question shows the meaning, so the picture belongs to it; the word itself is still hidden. */
    @Test fun aReviewShowsThePictureWithTheMeaning() = runDesktopComposeUiTest(720, 1560) {
        val app = TestApp(); app.profile()
        runBlocking { app.services.wordLevels.add(WordLists.of(LanguageCode.ENGLISH).byId.getValue("en_w_apple")) }
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.PRACTICE), Route.Review)) }
        waitUntil("the review", timeoutMillis = 15_000) { onAllNodesWithText("I don't remember", substring = true).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(1, pictures()); shot("word-picture-review")
        assertEquals(0, onAllNodesWithText("apple").fetchSemanticsNodes().size)
    }

    @Test fun aNewWordCardInALessonShowsThePicture() = runDesktopComposeUiTest(720, 1560) {
        val app = TestApp(); app.profile()
        // The first lesson whose first card is a pictured word.
        val list = WordLists.of(LanguageCode.ENGLISH)
        val lesson = (2..4).firstNotNullOf { level -> (1..20).map { com.polyglot.academy.core.content.WordLessons.build(list, level, it) }.firstOrNull { l ->
            (l.exercises.first() as? com.polyglot.academy.core.model.Exercise.Flashcard)?.let { WordPictures.nameOf(it.vocabularyId) } != null } }
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.HOME), Route.LessonPlayer(lesson.id))) }
        waitFor("Continue")
        assertEquals(1, pictures()); shot("word-picture-lesson")
    }
}
