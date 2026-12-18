package com.polyglot.academy.ui

import com.polyglot.academy.core.relax.Relaxation
import com.polyglot.academy.ui.i18n.ArabicStrings
import com.polyglot.academy.ui.i18n.EnglishStrings
import com.polyglot.academy.ui.i18n.K
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * ADR-013: the app makes no learning claims that research does not support (learning while
 * asleep, hypnosis, subliminal input, guaranteed or effortless fluency). The help page answers
 * the sleep question honestly, and that answer must stay a denial.
 */
class LearningClaimsTest {
    private val english = listOf(
        Regex("""(learn|study|vocabulary|words?)[^.!?]{0,40}(while (you|I) sleep|while asleep|in your sleep)""", RegexOption.IGNORE_CASE),
        Regex("""sleep[- ]learning""", RegexOption.IGNORE_CASE),
        Regex("""hypno""", RegexOption.IGNORE_CASE),
        Regex("""subliminal""", RegexOption.IGNORE_CASE),
        Regex("""guarantee""", RegexOption.IGNORE_CASE),
        Regex("""fluent in \d+""", RegexOption.IGNORE_CASE),
        Regex("""effortless""", RegexOption.IGNORE_CASE),
    )
    private val arabic = listOf(
        Regex("""أثناء النوم"""), Regex("""وأنت نائم"""), Regex("""في نومك"""), Regex("""تنويم"""),
        Regex("""اللاوعي"""), Regex("""مضمون"""), Regex("""دون جهد"""), Regex("""بلا جهد"""),
    )
    /** The honest FAQ entry about sleep; it may name the claim because it denies it. */
    private val sleepFaq = setOf(K.HELP_Q6, K.HELP_A6)

    @Test
    fun noInterfaceTextClaimsUnsupportedLearningEffects() {
        val hits = EnglishStrings.table.filterKeys { it !in sleepFaq }
            .filterValues { v -> english.any { it.containsMatchIn(v) } }.keys +
            ArabicStrings.table.filterKeys { it !in sleepFaq }
                .filterValues { v -> arabic.any { it.containsMatchIn(v) } }.keys
        assertTrue(hits.isEmpty(), "Unsupported learning claim in: $hits")
    }

    @Test
    fun theSleepQuestionIsAnsweredWithADenial() {
        assertTrue(EnglishStrings.table.getValue(K.HELP_A6).startsWith("No"))
        assertTrue(ArabicStrings.table.getValue(K.HELP_A6).startsWith("لا"))
    }

    @Test
    fun relaxationExercisesClaimNoLearningEffect() {
        Relaxation.patterns.forEach { p ->
            listOf(p.title, p.description, p.purpose).forEach { g ->
                assertTrue(english.none { it.containsMatchIn(g.en) }, "${p.id}: ${g.en}")
                assertTrue(arabic.none { it.containsMatchIn(g.ar) }, "${p.id}: ${g.ar}")
                assertTrue(!Regex("""\b(learn|remember|memori[sz]e)""", RegexOption.IGNORE_CASE).containsMatchIn(g.en), "${p.id}: ${g.en}")
            }
        }
    }
}
