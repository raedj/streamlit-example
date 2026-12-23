package com.polyglot.academy.core.assessment

import com.polyglot.academy.core.content.LanguageCurriculum
import com.polyglot.academy.core.model.CefrLevel
import com.polyglot.academy.core.model.Exercise
import com.polyglot.academy.core.model.ExerciseAttempt
import com.polyglot.academy.core.model.Gloss
import com.polyglot.academy.core.model.Skill
import com.polyglot.academy.core.speaking.LevelProgress

/** One "I can…" statement and whether the app has seen the learner do it. */
data class CanDoStatus(
    val skill: Skill,
    val level: CefrLevel,
    val text: Gloss,
    val verified: Boolean,
    /** Speaking: missions passed. Other skills: exercises answered right (latest answer) out of those in the course at this level. */
    val done: Int,
    val total: Int,
)

/**
 * "I can…" statements per skill and level (ADVISORY_BOARD REC-010). A statement is marked only when the app saw
 * the task done, never from a self-rating:
 *  - speaking: the speaking mission it belongs to was passed (the mission's own statement);
 *  - listening, reading and writing: at least [MIN_SHARE] of the checked exercises of that skill in the course's
 *    lessons of that level were answered right the last time, with at least [MIN_ANSWERED] of them answered.
 * The statements were written for this app; they describe what the course's tasks ask, and are not a certificate.
 */
object CanDo {
    const val MIN_SHARE = 0.8
    const val MIN_ANSWERED = 8
    /** A level offers a statement only when the course has at least this many checked exercises of the skill there. */
    const val MIN_EXERCISES = 5
    val skills = listOf(Skill.LISTENING, Skill.READING, Skill.WRITING)
    val levels = listOf(CefrLevel.A1, CefrLevel.A2, CefrLevel.B1, CefrLevel.B2)

    private fun g(en: String, ar: String) = Gloss(en, ar)

    val statements: Map<Pair<Skill, CefrLevel>, Gloss> = mapOf(
        (Skill.LISTENING to CefrLevel.A1) to g("I can recognise familiar words and very short phrases when they are spoken slowly.", "أستطيع أن أتعرّف على كلمات مألوفة وعبارات قصيرة جدًا حين تُقال ببطء."),
        (Skill.LISTENING to CefrLevel.A2) to g("I can catch the main point of short, clear sentences about everyday things.", "أستطيع أن أفهم الفكرة الأساسية في جمل قصيرة وواضحة عن أمور الحياة اليومية."),
        (Skill.LISTENING to CefrLevel.B1) to g("I can follow sentences on familiar topics at a normal pace and write them down.", "أستطيع أن أتابع جملًا عن مواضيع مألوفة بسرعة عادية وأكتبها."),
        (Skill.LISTENING to CefrLevel.B2) to g("I can understand longer spoken sentences with less common words.", "أستطيع أن أفهم جملًا منطوقة أطول فيها كلمات أقل شيوعًا."),
        (Skill.READING to CefrLevel.A1) to g("I can read short signs, words and simple sentences.", "أستطيع أن أقرأ لافتات قصيرة وكلمات وجملًا بسيطة."),
        (Skill.READING to CefrLevel.A2) to g("I can read short everyday texts and answer simple questions about them.", "أستطيع أن أقرأ نصوصًا يومية قصيرة وأجيب عن أسئلة بسيطة عنها."),
        (Skill.READING to CefrLevel.B1) to g("I can read texts on familiar topics and find the information I need.", "أستطيع أن أقرأ نصوصًا في مواضيع مألوفة وأجد فيها ما أحتاجه من معلومات."),
        (Skill.READING to CefrLevel.B2) to g("I can read longer texts and follow the writer's point.", "أستطيع أن أقرأ نصوصًا أطول وأتابع ما يقصده الكاتب."),
        (Skill.WRITING to CefrLevel.A1) to g("I can write words and short sentences about myself.", "أستطيع أن أكتب كلمات وجملًا قصيرة عن نفسي."),
        (Skill.WRITING to CefrLevel.A2) to g("I can write short sentences about my day, my plans and what I like.", "أستطيع أن أكتب جملًا قصيرة عن يومي وخططي وما أحبّه."),
        (Skill.WRITING to CefrLevel.B1) to g("I can write connected sentences about familiar topics.", "أستطيع أن أكتب جملًا مترابطة عن مواضيع مألوفة."),
        (Skill.WRITING to CefrLevel.B2) to g("I can write clear sentences that explain an opinion.", "أستطيع أن أكتب جملًا واضحة أشرح فيها رأيًا."),
    )

    /** Exercises the app checks itself; shown cards, unheard speech and free writing prove nothing. */
    fun checked(e: Exercise): Boolean = when (e) {
        is Exercise.Flashcard, is Exercise.GrammarNote, is Exercise.FreeWriting, is Exercise.SpeakRepeat -> false
        else -> true
    }

    /** The checked exercises of [skill] in the course's lessons of [level]. */
    fun evidence(curriculum: LanguageCurriculum, skill: Skill, level: CefrLevel): Set<String> =
        curriculum.lessons.filter { it.level == level }.flatMap { it.exercises }.filter { it.skill == skill && checked(it) }.map { it.id }.toSet()

    fun status(curriculum: LanguageCurriculum, attempts: List<ExerciseAttempt>, speaking: List<LevelProgress>): List<CanDoStatus> {
        val latest = attempts.filter { it.language == curriculum.language }.groupBy { it.exerciseId }.mapValues { (_, a) -> a.maxBy { it.answeredAtMillis }.correct }
        val skillStatements = skills.flatMap { skill ->
            levels.mapNotNull { level ->
                val ids = evidence(curriculum, skill, level)
                if (ids.size < MIN_EXERCISES) return@mapNotNull null
                val answered = ids.filter { it in latest }
                val right = answered.count { latest.getValue(it) }
                val verified = answered.size >= minOf(MIN_ANSWERED, ids.size) && right >= MIN_SHARE * ids.size
                CanDoStatus(skill, level, statements.getValue(skill to level), verified, right, ids.size)
            }
        }
        val speakingStatements = speaking.filter { it.level in levels }.flatMap { lp ->
            lp.missions.map { m -> CanDoStatus(Skill.SPEAKING, lp.level, m.mission.canDo, m.passed, if (m.passed) 1 else 0, 1) }
        }
        return skillStatements + speakingStatements
    }
}
