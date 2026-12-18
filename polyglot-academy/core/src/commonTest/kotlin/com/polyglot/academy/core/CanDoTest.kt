package com.polyglot.academy.core

import com.polyglot.academy.core.assessment.CanDo
import com.polyglot.academy.core.content.Curriculum
import com.polyglot.academy.core.model.ExerciseAttempt
import com.polyglot.academy.core.model.LanguageCode
import com.polyglot.academy.core.model.Skill
import com.polyglot.academy.core.speaking.LevelProgress
import com.polyglot.academy.core.speaking.MissionStatus
import com.polyglot.academy.core.speaking.SpeakingPath
import kotlin.math.ceil
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** "I can…" statements are marked only from results (ADVISORY_BOARD REC-010). */
class CanDoTest {
    private val taught = listOf(LanguageCode.ENGLISH, LanguageCode.MANDARIN, LanguageCode.MALAY)

    private fun attempt(id: String, right: Boolean, at: Long) =
        ExerciseAttempt("a_${id}_$at", null, id, LanguageCode.ENGLISH, Skill.READING, 1, right, if (right) 1.0 else 0.0, 1_000, 0, at, "u")

    private fun speaking(passed: Set<String>) = SpeakingPath.levels.map { level ->
        LevelProgress(level, SpeakingPath.missions.filter { it.level == level }.map { MissionStatus(it, if (it.id in passed) 1 else 0, it.id in passed) })
    }

    @Test
    fun everyStatementIsTiedToTasksAndNothingIsMarkedWithoutResults() {
        for (lang in taught) {
            val c = Curriculum.of(lang)
            val list = CanDo.status(c, emptyList(), speaking(emptySet()))
            assertTrue(list.none { it.verified }, "$lang: nothing is marked before any result")
            list.filter { it.skill != Skill.SPEAKING }.forEach { st ->
                val ids = CanDo.evidence(c, st.skill, st.level)
                assertEquals(ids.size, st.total)
                assertTrue(ids.size >= CanDo.MIN_EXERCISES, "$lang ${st.skill} ${st.level}")
                val exercises = c.lessons.flatMap { it.exercises }.filter { it.id in ids }
                assertEquals(ids.size, exercises.size, "every linked exercise exists")
                assertTrue(exercises.all { it.skill == st.skill && CanDo.checked(it) }, "only checked exercises of the same skill count")
            }
            assertTrue(list.any { it.skill != Skill.SPEAKING }, "$lang offers at least one listening, reading or writing statement")
        }
        assertTrue(SpeakingPath.missions.all { it.canDo.en.startsWith("I can") && it.canDo.ar.startsWith("أستطيع") })
        assertEquals(CanDo.skills.size * CanDo.levels.size, CanDo.statements.size)
        assertTrue(CanDo.statements.values.all { it.en.startsWith("I can") && it.ar.startsWith("أستطيع") })
    }

    @Test
    fun aStatementNeedsMostOfItsExercisesRightTheLastTime() {
        val c = Curriculum.of(LanguageCode.ENGLISH)
        val st = CanDo.status(c, emptyList(), speaking(emptySet())).first { it.skill != Skill.SPEAKING }
        val ids = CanDo.evidence(c, st.skill, st.level).sorted()
        val need = ceil(CanDo.MIN_SHARE * ids.size).toInt()
        fun find(attempts: List<ExerciseAttempt>) = CanDo.status(c, attempts, speaking(emptySet())).first { it.skill == st.skill && it.level == st.level }
        val almost = ids.take(need - 1).map { attempt(it, true, 1) } + ids.drop(need - 1).map { attempt(it, false, 1) }
        assertFalse(find(almost).verified)
        val enough = ids.take(need).map { attempt(it, true, 1) }
        assertTrue(find(enough).verified)
        assertEquals(need, find(enough).done)
        // A later wrong answer counts over an earlier right one.
        assertFalse(find(enough + attempt(ids.first(), false, 2)).verified)
    }

    @Test
    fun aSpeakingStatementIsMarkedOnlyWhenItsMissionIsPassed() {
        val c = Curriculum.of(LanguageCode.ENGLISH)
        val first = SpeakingPath.missions.first()
        val list = CanDo.status(c, emptyList(), speaking(setOf(first.id))).filter { it.skill == Skill.SPEAKING }
        assertEquals(listOf(first.canDo), list.filter { it.verified }.map { it.text })
    }
}
