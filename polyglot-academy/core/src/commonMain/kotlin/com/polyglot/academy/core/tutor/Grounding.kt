package com.polyglot.academy.core.tutor

import com.polyglot.academy.core.content.Curriculum
import com.polyglot.academy.core.model.CefrLevel
import com.polyglot.academy.core.model.GrammarTopic
import com.polyglot.academy.core.model.LanguageCode
import kotlin.math.ln

/**
 * Picks short passages from the app's own course to put in the AI tutor's prompt before it replies (ADVISORY_BOARD
 * REC-005), so its corrections follow the course instead of only the model's memory. Plain word matching, no vector
 * search: grammar topics whose examples and common mistakes share rare words with the learner's message, and course
 * words the message uses. Bounded by [MAX_CHARS] so a slow model is not given a much longer prompt.
 */
object Grounding {
    const val MAX_CHARS = 1_200
    const val MAX_TOPICS = 2
    const val MAX_WORDS = 6
    /** A topic needs at least this much rare-word overlap to be attached. */
    const val MIN_SCORE = 1.5

    private val word = Regex("[\\p{L}']+")
    private fun isHan(c: Char) = c.code in 0x4E00..0x9FFF

    /** Lower-case words; for Chinese, which has no spaces, pairs of neighbouring characters. */
    fun tokens(text: String): Set<String> = buildSet {
        word.findAll(text.lowercase()).forEach { m ->
            val w = m.value.trim('\'')
            if (w.any(::isHan)) {
                val han = w.filter(::isHan)
                han.windowed(2).forEach { add(it) }
            } else if (w.length >= 2) add(w)
        }
    }

    private fun topicText(t: GrammarTopic) = buildString {
        append(t.title.en).append(' ')
        t.examples.forEach { append(it.sentence).append(' ') }
        t.commonMistakes.forEach { append(it.en).append(' ') }
    }

    /** Grammar topics up to one level above [level], best match first, with their scores. */
    fun topics(language: LanguageCode, text: String, level: CefrLevel): List<Pair<GrammarTopic, Double>> {
        val all = Curriculum.of(language).grammar.filter { it.level.ordinal <= level.ordinal + 1 }
        if (all.isEmpty()) return emptyList()
        val docs = all.associateWith { tokens(topicText(it)) }
        val df = HashMap<String, Int>()
        docs.values.forEach { d -> d.forEach { df[it] = (df[it] ?: 0) + 1 } }
        val asked = tokens(text)
        return docs.map { (t, d) -> t to asked.filter { it in d }.sumOf { ln((all.size + 1.0) / df.getValue(it)) } }
            .filter { it.second >= MIN_SCORE }
            .sortedByDescending { it.second }
            .take(MAX_TOPICS)
    }

    /** The passages for one reply, each one line, within [MAX_CHARS] in total. */
    fun passages(language: LanguageCode, text: String, level: CefrLevel): List<String> {
        val out = mutableListOf<String>()
        var used = 0
        fun add(p: String) { if (used + p.length <= MAX_CHARS) { out += p; used += p.length } }
        topics(language, text, level).forEach { (t, _) ->
            val right = t.examples.filter { !it.isIncorrect }.take(2).joinToString("; ") { it.sentence }
            val mistake = t.commonMistakes.firstOrNull()?.en?.let { " Common mistake: $it" } ?: ""
            add("Grammar \"${t.title.en}\" (${t.level.label}): ${t.rule.en} Correct examples: $right.$mistake")
        }
        val asked = tokens(text)
        Curriculum.of(language).vocabulary
            .filter { v -> tokens(v.term).let { it.isNotEmpty() && asked.containsAll(it) } }
            .distinctBy { it.term.lowercase() }
            .take(MAX_WORDS)
            .forEach { v -> add("Word: ${v.term}${v.pronunciation?.let { " ($it)" } ?: ""} = ${v.meaning.en}") }
        return out
    }

    /** The prompt section; empty when nothing in the course matches. */
    fun section(passages: List<String>): String = if (passages.isEmpty()) "" else buildString {
        appendLine("Reference from the app's own course, checked content. Keep your corrections and explanations consistent with it; " +
            "do not call something wrong that it shows as correct. If it does not cover the point, rely on your knowledge but say when you are not sure.")
        passages.forEach { appendLine("- $it") }
    }
}
