package com.polyglot.academy.core

import com.polyglot.academy.core.content.Curriculum
import com.polyglot.academy.core.content.Immersion
import com.polyglot.academy.core.model.CefrLevel
import com.polyglot.academy.core.model.Exercise
import com.polyglot.academy.core.model.LanguageCode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Instructions in the language being learned from level A2 (ADVISORY_BOARD REC-012). */
class ImmersionTest {
    private fun shared(lang: LanguageCode) = Curriculum.of(lang).lessons.flatMap { it.exercises }
        .filter { it !is Exercise.WriteCharacter }.map { it.instruction }.groupingBy { it }.eachCount().filterValues { it >= 20 }.keys

    @Test
    fun everyInstructionTheCoursesRepeatHasATargetLanguageVersion() {
        for (lang in Immersion.languages) {
            val missing = shared(lang).filter { Immersion.instruction(lang, CefrLevel.B1, it) == null }
            assertTrue(missing.isEmpty(), "$lang: no target-language text for ${missing.map { it.en }}")
        }
        val tone = Curriculum.of(LanguageCode.MANDARIN).lessons.flatMap { it.exercises }.first { it is Exercise.ToneChoice }.instruction
        assertTrue(Immersion.instruction(LanguageCode.MANDARIN, CefrLevel.A2, tone)!!.reading!!.isNotBlank(), "Mandarin comes with pinyin")
    }

    @Test
    fun beginnersAndOtherLanguagesKeepTheExplanationLanguage() {
        val any = shared(LanguageCode.ENGLISH).first()
        assertNull(Immersion.instruction(LanguageCode.ENGLISH, CefrLevel.A1, any), "A1 keeps the explanation language")
        assertEquals(any.en, Immersion.instruction(LanguageCode.ENGLISH, CefrLevel.A2, any)?.text)
        assertNull(Immersion.instruction(LanguageCode.FRENCH, CefrLevel.B1, any), "frozen courses are not covered")
        assertNull(Immersion.instruction(LanguageCode.ENGLISH, CefrLevel.B1, com.polyglot.academy.core.model.Gloss("Only here.", "هنا فقط.")))
    }
}
