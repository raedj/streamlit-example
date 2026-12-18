package com.polyglot.academy.core

import com.polyglot.academy.core.content.Curriculum
import com.polyglot.academy.core.content.WordLessons
import com.polyglot.academy.core.model.Exercise
import com.polyglot.academy.core.model.LanguageCode
import com.polyglot.academy.core.wordlist.WordLists
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Wrong options in word questions say why they are wrong (ADVISORY_BOARD REC-008). */
class ChoiceNotesTest {
    private fun wordQuestions(): List<Exercise.MultipleChoice> = listOf(LanguageCode.ENGLISH, LanguageCode.MANDARIN, LanguageCode.MALAY).flatMap { lang ->
        val lessons = Curriculum.of(lang).sequencer.orderedLessons() + (1..3).map { WordLessons.build(WordLists.of(lang), 1, it) }
        lessons.flatMap { it.exercises }.filterIsInstance<Exercise.MultipleChoice>().filter { "_mc_" in it.id || "_listen_" in it.id }
    }

    @Test
    fun everyWrongOptionOfAWordQuestionHasANoteAndTheRightOneHasNone() {
        val questions = wordQuestions()
        assertTrue(questions.size > 100, "only ${questions.size} word questions")
        for (q in questions) {
            val notes = assertNotNull(q.optionNotes, q.id)
            assertEquals(q.options.size, notes.size, q.id)
            assertNull(notes[q.correctIndex], q.id)
            notes.forEachIndexed { i, n ->
                if (i == q.correctIndex) return@forEachIndexed
                assertNotNull(n, "${q.id} option $i")
                assertTrue(n.en.isNotBlank() && n.ar.isNotBlank(), q.id)
            }
        }
    }

    @Test
    fun aMeaningNoteNamesTheWordItBelongsToAndAWordNoteGivesItsMeaning() {
        val questions = wordQuestions()
        val meaning = questions.first { "_mc_" in it.id && it.optionGlosses != null }
        val wrong = meaning.options.indices.first { it != meaning.correctIndex }
        // The option is another word's meaning; its note names that word, which is not the word asked about.
        val note = meaning.optionNotes!![wrong]!!
        assertTrue("“${meaning.prompt}”" !in note.en, note.en)
        val listen = questions.first { "_listen_" in it.id }
        val w = listen.options.indices.first { it != listen.correctIndex }
        assertTrue(listen.optionNotes!![w]!!.en.startsWith("“${listen.options[w]}” means"), listen.optionNotes!![w]!!.en)
    }
}
