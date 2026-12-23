package com.polyglot.academy.core

import com.polyglot.academy.core.content.Curriculum
import com.polyglot.academy.core.model.CefrLevel
import com.polyglot.academy.core.model.CorrectionIntensity
import com.polyglot.academy.core.model.LanguageCode
import com.polyglot.academy.core.tutor.Grounding
import com.polyglot.academy.core.tutor.TutorContext
import com.polyglot.academy.core.tutor.TutorPromptBuilder
import com.polyglot.academy.core.tutor.TutorResponseParser
import com.polyglot.academy.core.tutor.TutorRoster
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The AI tutor's prompt carries matching passages from the app's own course (ADVISORY_BOARD REC-005). */
class GroundingTest {
    private fun top(lang: LanguageCode, text: String, level: CefrLevel = CefrLevel.B1) = Grounding.topics(lang, text, level).firstOrNull()?.first?.id

    @Test
    fun aLearnersEnglishMistakeFindsTheMatchingGrammarTopic() {
        assertEquals("en_g_comparatives", top(LanguageCode.ENGLISH, "This shirt is more cheaper than the blue one"))
        assertEquals("en_g_to_be", top(LanguageCode.ENGLISH, "My brother doctor and I is happy"))
        assertEquals("en_g_would_like", top(LanguageCode.ENGLISH, "Could I have the menu please"))
        assertEquals(null, top(LanguageCode.ENGLISH, "Wow"), "nothing is attached when nothing matches")
    }

    @Test
    fun everyTopicsOwnExampleFindsItInTheThreeTaughtLanguages() {
        for (lang in listOf(LanguageCode.ENGLISH, LanguageCode.MANDARIN, LanguageCode.MALAY)) {
            val topics = Curriculum.of(lang).grammar
            assertTrue(topics.isNotEmpty())
            val missed = topics.filter { t ->
                val ex = t.examples.firstOrNull { !it.isIncorrect } ?: return@filter false
                Grounding.topics(lang, ex.sentence, CefrLevel.C2).none { it.first.id == t.id }
            }.map { it.id }
            // A short example can share no rare word with its topic's other text; most must still be found.
            assertTrue(missed.size * 5 <= topics.size, "$lang: ${missed.size} of ${topics.size} not found: $missed")
        }
    }

    @Test
    fun passagesStayWithinTheBudgetAndReachThePromptOnlyWhenTheyExist() {
        val text = "This shirt is more cheaper than the blue one, could I have the menu, I is happy"
        val p = Grounding.passages(LanguageCode.ENGLISH, text, CefrLevel.B1)
        assertTrue(p.isNotEmpty() && p.sumOf { it.length } <= Grounding.MAX_CHARS)
        assertTrue(p.first().startsWith("Grammar \""))
        val ctx = TutorContext(TutorRoster.byId("emma")!!, LanguageCode.ENGLISH, LanguageCode.ARABIC, CefrLevel.A2, CorrectionIntensity.BALANCED, null, false)
        val withRef = TutorPromptBuilder.systemPrompt(ctx.copy(grounding = p))
        assertTrue("Reference from the app's own course" in withRef && p.all { it in withRef })
        assertFalse("Reference from the app's own course" in TutorPromptBuilder.systemPrompt(ctx))
        // The short prompt for a model on the phone stays short.
        assertFalse("Reference from" in TutorPromptBuilder.compactPrompt(ctx.copy(grounding = p)))
    }

    @Test
    fun correctionsFromAModelAreMarkedAsAi() {
        val r = TutorResponseParser.parse("""{"reply":"Nice!","corrections":[{"original":"I is","corrected":"I am","explanation":"x","severity":"minor"}]}""", "OPENAI")
        assertTrue(r.corrections.single().fromAi)
        assertTrue(TutorResponseParser.parseCompact("Correction: I am happy.\nGreat!", "I is happy.", "ON_DEVICE").corrections.single().fromAi)
    }
}
