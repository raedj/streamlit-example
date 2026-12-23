package com.polyglot.academy.core.content

import com.polyglot.academy.core.model.Gloss

/**
 * Why a wrong option is wrong, for word questions built from the word lists (ADVISORY_BOARD REC-008). The notes
 * come from the words' own entries, so a mistake also teaches the word that was picked by mistake. The correct
 * option has no note.
 */
object ChoiceNotes {
    /** Options are meanings of [terms]; picking another word's meaning says which word it belongs to. */
    fun forMeanings(terms: List<String>, correctIndex: Int): List<Gloss?> = terms.mapIndexed { i, term ->
        if (i == correctIndex) null else Gloss("This meaning belongs to “$term”.", "هذا المعنى لكلمة «$term».")
    }

    /** Options are the words themselves (heard, then chosen); picking another word says what it means. */
    fun forWords(terms: List<String>, meanings: List<Gloss>, correctIndex: Int): List<Gloss?> = terms.mapIndexed { i, term ->
        if (i == correctIndex) null else Gloss("“$term” means “${meanings[i].en}”.", "«$term» تعني «${meanings[i].ar}».")
    }
}
