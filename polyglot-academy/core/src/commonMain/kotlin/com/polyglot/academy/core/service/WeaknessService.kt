package com.polyglot.academy.core.service

import com.polyglot.academy.core.content.Curriculum
import com.polyglot.academy.core.learning.WeakTopic
import com.polyglot.academy.core.learning.Weakness
import com.polyglot.academy.core.model.Exercise
import com.polyglot.academy.core.model.LanguageCode
import com.polyglot.academy.core.repo.ProfileRepository
import com.polyglot.academy.core.repo.ProgressRepository
import com.polyglot.academy.core.util.MILLIS_PER_DAY
import com.polyglot.academy.core.util.TimeSource
import kotlinx.coroutines.flow.first

/** Suggests one short session a day on the topic the learner keeps getting wrong (ADVISORY_BOARD REC-011). */
class WeaknessService(
    private val progress: ProgressRepository,
    private val profiles: ProfileRepository,
    private val clock: TimeSource,
) {
    /** The topic to suggest now, or null: nothing is weak, or a weak-point session was already done today. */
    suspend fun suggestion(language: LanguageCode): WeakTopic? {
        val now = clock.nowMillis()
        val practised = profiles.currentProfile().weakPractisedAt
        if (practised.values.any { now - it < QUIET_MILLIS }) return null
        return topics(language).firstOrNull { session(language, it.key).size >= MIN_EXERCISES }
    }

    suspend fun topics(language: LanguageCode): List<WeakTopic> =
        Weakness.topics(progress.mistakes(language).first(), Curriculum.of(language), profiles.currentProfile().weakPractisedAt, clock.nowMillis())

    suspend fun topic(language: LanguageCode, key: String): WeakTopic? =
        topics(language).firstOrNull { it.key == key } ?: when {
            key == Weakness.TONES -> WeakTopic(key, Weakness.TONES_TITLE, 0)
            else -> Curriculum.of(language).grammarById[key.removePrefix("g:")]?.let { WeakTopic(key, it.title, 0, it.id) }
        }

    suspend fun session(language: LanguageCode, key: String): List<Exercise> {
        val wrong = progress.mistakes(language).first().filter { !it.resolved }.map { it.sourceId }.toSet()
        return Weakness.session(key, Curriculum.of(language), wrong)
    }

    /** Marks [key] as practised now, so earlier mistakes on it stop counting and no other suggestion comes today. */
    suspend fun finished(key: String) {
        val now = clock.nowMillis()
        profiles.updateProfile { it.copy(weakPractisedAt = it.weakPractisedAt + (key to now)) }
    }

    companion object {
        const val MIN_EXERCISES = 3
        /** At most one suggestion a day. */
        const val QUIET_MILLIS = MILLIS_PER_DAY * 20 / 24
    }
}
