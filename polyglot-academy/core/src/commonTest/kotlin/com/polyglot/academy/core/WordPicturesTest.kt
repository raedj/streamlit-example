package com.polyglot.academy.core

import com.polyglot.academy.core.content.ContentDisputes
import com.polyglot.academy.core.content.Curriculum
import com.polyglot.academy.core.content.WordLessons
import com.polyglot.academy.core.model.LanguageCode
import com.polyglot.academy.core.model.PartOfSpeech
import com.polyglot.academy.core.model.WORD_RECALL_MARK
import com.polyglot.academy.core.wordlist.WordLists
import com.polyglot.academy.core.wordlist.WordPictures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** ART-13: every picture belongs to a real word, and a word has the same picture wherever it appears. */
class WordPicturesTest {
    private val languages = listOf(LanguageCode.ENGLISH, LanguageCode.MANDARIN, LanguageCode.MALAY)

    /** A lesson item is the noun itself, or a phrase that contains it: "Call an ambulance!". */
    @Test fun everyPictureIdIsANounOrAPhraseWithIt() {
        val hidden = languages.flatMap { ContentDisputes.of(it) }.toSet()
        val seen = languages.flatMap { l ->
            val list = WordLists.of(l).entries.filter { WordPictures.nameOf(it.id) != null }
            list.forEach { assertEquals(PartOfSpeech.NOUN, it.partOfSpeech, it.id) }
            list.mapNotNull { e -> e.vocabularyId?.let { Curriculum.of(l).vocabularyById.getValue(it) to e } }.forEach { (item, e) ->
                assertTrue(item.partOfSpeech == PartOfSpeech.NOUN || item.term.contains(e.term, ignoreCase = true), "${item.id}: ${item.term}")
            }
            list.flatMap { listOfNotNull(it.id, it.vocabularyId) }
        }.toSet()
        assertEquals(emptySet(), WordPictures.wordIds - seen - hidden, "ids no list has")
        assertEquals(WordPictures.names, WordPictures.wordIds.mapNotNull { WordPictures.nameOf(it) }.toSet(), "a picture no word uses")
    }

    @Test fun lessonsAndReviewsShowTheSamePictureAsTheWordList() = languages.forEach { l ->
        val pictured = WordLists.of(l).entries.filter { WordPictures.nameOf(it.id) != null }
        assertTrue(pictured.size >= 150, "${l.tag}: ${pictured.size} words with a picture")
        pictured.forEach { assertEquals(WordPictures.nameOf(it.id), WordPictures.nameOf(it.reviewId), it.id) }
    }

    /** The lesson screen finds the picture of a recall question by the word id at the end of the question's id. */
    @Test fun recallQuestionsLeadToTheirPicture() {
        val list = WordLists.of(LanguageCode.ENGLISH)
        val asked = (1..WordLessons.PER_LEVEL).flatMap { WordLessons.build(list, 2, it).exercises } + Curriculum.of(LanguageCode.ENGLISH).lessons.flatMap { it.exercises }
        val pictured = asked.filter { WORD_RECALL_MARK in it.id }.mapNotNull { WordPictures.nameOf(it.id.substringAfter(WORD_RECALL_MARK)) }
        assertTrue(pictured.toSet().size > 20 && "water" in pictured, "$pictured")
    }

    @Test fun everyPictureCanBeRead() = WordPictures.names.forEach { name ->
        val shapes = WordPictures.shapes(name)
        assertTrue(shapes.isNotEmpty(), name)
        shapes.forEach { assertTrue(WordPictures.colour(it.colour) ushr 24 == 0xFFL, name) }
    }

    @Test fun wordsThatAPictureWouldMisleadHaveNone() {
        // A sports fan, the feelings of the heart, chalk, and a dish of food.
        listOf("en_w_fan", "ms_w_hati", "ms_w_kapur", "zh_w_cai").forEach { id ->
            assertNotNull(languages.firstNotNullOfOrNull { WordLists.of(it).byId[id] }, id)
            assertNull(WordPictures.nameOf(id), id)
        }
        assertNull(WordPictures.nameOf(null))
    }
}
