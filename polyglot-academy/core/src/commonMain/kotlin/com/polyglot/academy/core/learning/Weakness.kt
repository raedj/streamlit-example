package com.polyglot.academy.core.learning

import com.polyglot.academy.core.content.LanguageCurriculum
import com.polyglot.academy.core.model.Exercise
import com.polyglot.academy.core.model.ExerciseAttempt
import com.polyglot.academy.core.model.Gloss
import com.polyglot.academy.core.model.Lesson
import com.polyglot.academy.core.model.Mistake
import com.polyglot.academy.core.model.WORD_RECALL_MARK
import com.polyglot.academy.core.util.MILLIS_PER_DAY

/** A topic the learner keeps getting wrong, with how often in the window. */
data class WeakTopic(val key: String, val title: Gloss, val mistakes: Int, val grammarTopicId: String? = null)

/**
 * Groups recent mistakes by what they are about, not item by item (ADVISORY_BOARD REC-011): five wrong answers
 * in lessons on one grammar point become one short session on that point. Words are left to the review queue,
 * which already schedules each word the learner forgets.
 */
object Weakness {
    const val WINDOW_DAYS = 21
    /** Mistakes on one topic in the window before it is suggested. */
    const val THRESHOLD = 3
    const val SESSION = 8
    const val TONES = "tones"
    private const val GRAMMAR = "g:"
    val TONES_TITLE = Gloss("Mandarin tones", "النغمات الصينية")

    /** Exercises that practise a grammar point by themselves (no audio, no free answer, no single word). */
    fun practisesGrammar(e: Exercise): Boolean = when (e) {
        is Exercise.FillInBlank, is Exercise.SentenceOrder -> true
        is Exercise.MultipleChoice -> e.audioText == null && "_mc_" !in e.id
        is Exercise.Translate -> WORD_RECALL_MARK !in e.id
        else -> false
    }

    /** The topic a mistake belongs to, or null when it is not one this engine groups. */
    fun topicOf(sourceId: String, index: Map<String, Pair<Lesson, Exercise>>): String? {
        val (lesson, exercise) = index[sourceId] ?: return null
        if (exercise is Exercise.ToneChoice) return TONES
        val topic = lesson.grammarTopicId ?: return null
        return if (practisesGrammar(exercise)) GRAMMAR + topic else null
    }

    fun index(curriculum: LanguageCurriculum): Map<String, Pair<Lesson, Exercise>> =
        curriculum.lessons.flatMap { l -> l.exercises.map { it.id to (l to it) } }.toMap()

    /**
     * Topics with at least [THRESHOLD] mistakes in the last [WINDOW_DAYS] days, most first. A mistake made before
     * the topic was last practised here does not count again, so one session clears the suggestion until new
     * mistakes come.
     */
    fun topics(mistakes: List<Mistake>, curriculum: LanguageCurriculum, practisedAt: Map<String, Long>, now: Long): List<WeakTopic> {
        val index = index(curriculum)
        val since = now - WINDOW_DAYS * MILLIS_PER_DAY
        return mistakes.filter { it.language == curriculum.language && it.occurredAtMillis >= since }
            .mapNotNull { m -> topicOf(m.sourceId, index)?.let { it to m } }
            .filter { (key, m) -> m.occurredAtMillis > (practisedAt[key] ?: 0L) }
            .groupBy({ it.first }, { it.second })
            .map { (key, ms) -> key to ms.sumOf { it.occurrences.coerceAtLeast(1) } }
            .filter { it.second >= THRESHOLD }
            .mapNotNull { (key, n) ->
                if (key == TONES) WeakTopic(key, TONES_TITLE, n)
                else curriculum.grammarById[key.removePrefix(GRAMMAR)]?.let { WeakTopic(key, it.title, n, it.id) }
            }
            .sortedWith(compareByDescending<WeakTopic> { it.mistakes }.thenBy { it.key })
    }

    /** Up to [SESSION] exercises on [key], those answered wrongly first, then the rest in course order. */
    fun session(key: String, curriculum: LanguageCurriculum, wrongIds: Set<String>): List<Exercise> {
        val ordered = curriculum.sequencer.orderedLessons().ifEmpty { curriculum.lessons }
        val all = if (key == TONES) ordered.flatMap { it.exercises }.filterIsInstance<Exercise.ToneChoice>()
        else {
            val topic = key.removePrefix(GRAMMAR)
            (ordered + curriculum.lessons).distinctBy { it.id }.filter { it.grammarTopicId == topic }.flatMap { it.exercises }.filter(::practisesGrammar)
        }
        val unique = all.distinctBy { it.id }
        return (unique.filter { it.id in wrongIds } + unique.filter { it.id !in wrongIds }).take(SESSION)
    }
}

/** How often the learner answered one topic right in the report window. */
data class TopicScore(val key: String, val title: Gloss, val attempts: Int, val correct: Int) {
    val accuracy: Double get() = if (attempts == 0) 0.0 else correct.toDouble() / attempts
}

data class ReportCard(val strongest: List<TopicScore>, val weakest: List<TopicScore>)

/**
 * The strengths and weaknesses card on the progress screen (ADVISORY_BOARD REC-021): the learner's best and
 * worst grammar topics (and Mandarin tones) by share of right answers in the last [WINDOW_DAYS] days. Topics are
 * grouped as in [Weakness]; a topic needs [MIN_ATTEMPTS] answers to be judged, so one slip does not make it weak.
 */
object TopicReport {
    const val WINDOW_DAYS = 28
    const val MIN_ATTEMPTS = 5
    const val STRONG_AT = 0.85
    const val WEAK_BELOW = 0.7
    const val SHOWN = 3

    fun scores(attempts: List<ExerciseAttempt>, curriculum: LanguageCurriculum, now: Long): List<TopicScore> {
        val index = Weakness.index(curriculum)
        val since = now - WINDOW_DAYS * MILLIS_PER_DAY
        return attempts.filter { it.language == curriculum.language && it.answeredAtMillis in since..now }
            .mapNotNull { a -> Weakness.topicOf(a.exerciseId, index)?.let { it to a } }
            .groupBy({ it.first }, { it.second })
            .mapNotNull { (key, list) ->
                val title = if (key == Weakness.TONES) Weakness.TONES_TITLE else curriculum.grammarById[key.removePrefix("g:")]?.title
                title?.let { TopicScore(key, it, list.size, list.count { a -> a.correct }) }
            }
            .filter { it.attempts >= MIN_ATTEMPTS }
    }

    fun card(attempts: List<ExerciseAttempt>, curriculum: LanguageCurriculum, now: Long): ReportCard {
        val all = scores(attempts, curriculum, now)
        return ReportCard(
            strongest = all.filter { it.accuracy >= STRONG_AT }.sortedWith(compareByDescending<TopicScore> { it.accuracy }.thenByDescending { it.attempts }.thenBy { it.key }).take(SHOWN),
            weakest = all.filter { it.accuracy < WEAK_BELOW }.sortedWith(compareBy<TopicScore> { it.accuracy }.thenByDescending { it.attempts }.thenBy { it.key }).take(SHOWN),
        )
    }
}
