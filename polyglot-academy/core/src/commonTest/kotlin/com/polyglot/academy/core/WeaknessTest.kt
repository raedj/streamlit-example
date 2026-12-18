package com.polyglot.academy.core

import com.polyglot.academy.core.content.Curriculum
import com.polyglot.academy.core.learning.Weakness
import com.polyglot.academy.core.model.ErrorSeverity
import com.polyglot.academy.core.model.Exercise
import com.polyglot.academy.core.model.LanguageCode
import com.polyglot.academy.core.model.Mistake
import com.polyglot.academy.core.util.MILLIS_PER_DAY
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Mistakes grouped by topic into one suggested session (ADVISORY_BOARD REC-011). */
class WeaknessTest {
    private val now = 1_800_000_000_000L
    private val en = Curriculum.of(LanguageCode.ENGLISH)
    private val zh = Curriculum.of(LanguageCode.MANDARIN)

    /** A grammar topic of the English course and the grammar exercises of its lessons. */
    private val grammar = en.lessons.filter { it.grammarTopicId != null }
        .map { l -> l.grammarTopicId!! to l.exercises.filter(Weakness::practisesGrammar) }
        .first { it.second.size >= 2 }

    private fun mistake(source: String, daysAgo: Double, lang: LanguageCode = LanguageCode.ENGLISH, times: Int = 1) =
        Mistake("m_$source", lang, com.polyglot.academy.core.model.Skill.GRAMMAR, source, "p", "u", "c", null, ErrorSeverity.MODERATE, "x",
            now - (daysAgo * MILLIS_PER_DAY).toLong(), occurrences = times)

    @Test
    fun threeRecentMistakesOnOneGrammarPointMakeItWeak() {
        val (topic, exercises) = grammar
        val ms = listOf(mistake(exercises[0].id, 1.0, times = 2), mistake(exercises[1].id, 3.0))
        val weak = Weakness.topics(ms, en, emptyMap(), now).single()
        assertEquals("g:$topic", weak.key)
        assertEquals(3, weak.mistakes)
        assertEquals(topic, weak.grammarTopicId)
        assertEquals(en.grammarById.getValue(topic).title, weak.title)
    }

    @Test
    fun oldMistakesWordMistakesAndPractisedOnesDoNotCount() {
        val (topic, exercises) = grammar
        val word = en.lessons.flatMap { it.exercises }.first { it is Exercise.MultipleChoice && "_mc_" in it.id }
        // Too old.
        assertTrue(Weakness.topics(listOf(mistake(exercises[0].id, 30.0, times = 5)), en, emptyMap(), now).isEmpty())
        // A word question is the review queue's job.
        assertTrue(Weakness.topics(listOf(mistake(word.id, 1.0, times = 5)), en, emptyMap(), now).isEmpty())
        // Mistakes before the last session on the topic.
        val ms = listOf(mistake(exercises[0].id, 2.0, times = 4))
        assertTrue(Weakness.topics(ms, en, mapOf("g:$topic" to now - MILLIS_PER_DAY), now).isEmpty())
        assertEquals(1, Weakness.topics(ms, en, mapOf("g:$topic" to now - 3 * MILLIS_PER_DAY), now).size)
        // Another language's mistakes.
        assertTrue(Weakness.topics(listOf(mistake(exercises[0].id, 1.0, LanguageCode.MALAY, 5)), en, emptyMap(), now).isEmpty())
    }

    @Test
    fun theSessionStartsWithWhatWasWrongAndStaysOnTheTopic() {
        val (topic, _) = grammar
        val all = Weakness.session("g:$topic", en, emptySet())
        assertTrue(all.size in 2..Weakness.SESSION)
        val topicLessons = en.lessons.filter { it.grammarTopicId == topic }.flatMap { l -> l.exercises.map { it.id } }.toSet()
        assertTrue(all.all { it.id in topicLessons && Weakness.practisesGrammar(it) })
        val wrong = all.last().id
        assertEquals(wrong, Weakness.session("g:$topic", en, setOf(wrong)).first().id)
    }

    @Test
    fun mandarinToneMistakesBecomeAToneSession() {
        val tones = zh.lessons.flatMap { it.exercises }.filterIsInstance<Exercise.ToneChoice>()
        assertTrue(tones.size >= 3)
        val ms = tones.take(3).map { mistake(it.id, 1.0, LanguageCode.MANDARIN) }
        val weak = Weakness.topics(ms, zh, emptyMap(), now).single()
        assertEquals(Weakness.TONES, weak.key)
        val session = Weakness.session(Weakness.TONES, zh, ms.map { it.sourceId }.toSet())
        assertTrue(session.all { it is Exercise.ToneChoice })
        assertEquals(ms.map { it.sourceId }.toSet(), session.take(3).map { it.id }.toSet())
    }
}
