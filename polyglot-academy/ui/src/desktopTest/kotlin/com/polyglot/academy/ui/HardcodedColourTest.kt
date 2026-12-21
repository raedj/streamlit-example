package com.polyglot.academy.ui

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Screens and shared components take colours from the theme tokens, never literal values (ART-03,
 * 11-DESIGN-SYSTEM rule 1). A literal white on a light dark-mode colour is how the 2:1 microphone
 * icon and the illegible illustration letters happened.
 *
 * Allowed on purpose:
 * - designsystem/Tokens.kt: where the tokens live.
 * - designsystem/PolyIcons.kt: the drawing colour of the icons, always replaced by a tint.
 * - designsystem/Illustrations.kt above HeroIllustration: the teacher portraits (skin, hair, eyes),
 *   which are character art and do not change with the theme.
 * - feature/me/PhotoImport.kt: the crop frame drawn over the learner's photo, which is the same
 *   whatever the theme.
 * - feature/practice/Characters.kt: black ink on an off-screen bitmap used for stroke matching.
 */
class HardcodedColourTest {
    private val literal = Regex("""Color\.(White|Black)\b|Color\(0x""")
    private val root = File("src/commonMain/kotlin/com/polyglot/academy/ui")

    internal fun offending(relative: String, text: String): List<String> {
        val body = when (relative) {
            "designsystem/Tokens.kt", "designsystem/PolyIcons.kt", "feature/me/PhotoImport.kt", "feature/practice/Characters.kt" -> return emptyList()
            "designsystem/Illustrations.kt" -> text.substringAfter("fun HeroIllustration(", "")
            else -> text
        }
        return body.lines().filter { literal.containsMatchIn(it) && !it.trimStart().startsWith("//") && !it.trimStart().startsWith("*") }
            .map { "$relative: ${it.trim()}" }
    }

    @Test fun noLiteralColoursOutsideTheTokens() {
        assertTrue(root.isDirectory, "UI sources not found from ${File(".").absolutePath}")
        val found = root.walkTopDown().filter { it.isFile && it.extension == "kt" }
            .flatMap { offending(it.relativeTo(root).invariantSeparatorsPath, it.readText()) }.toList()
        assertTrue(found.isEmpty(), "Use a PolyglotTheme.colors token instead of:\n" + found.joinToString("\n"))
    }

    @Test fun theCheckCatchesTheOldMicrophoneLine() {
        val old = "MicVisualState.LISTENING -> Icon(Icons.Filled.Stop, null, tint = Color.White, modifier = Modifier.size(32.dp))"
        assertTrue(offending("designsystem/Components.kt", old).size == 1)
        assertTrue(offending("designsystem/Illustrations.kt", "val eye = Color(0xFF1F2328)\nfun HeroIllustration(k) {\n drawCircle(Color.White)\n}").size == 1)
    }
}
