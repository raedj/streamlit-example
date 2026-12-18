package com.polyglot.academy.ui.feature.practice

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.polyglot.academy.core.learning.WeakTopic
import com.polyglot.academy.core.model.Exercise
import com.polyglot.academy.core.model.LanguageCode
import com.polyglot.academy.ui.app.LoadContent
import com.polyglot.academy.ui.app.LocalApp
import com.polyglot.academy.ui.app.ScrollScreen
import com.polyglot.academy.ui.app.rememberLoader
import com.polyglot.academy.ui.app.rememberSpeaker
import com.polyglot.academy.ui.designsystem.FeedbackPanel
import com.polyglot.academy.ui.designsystem.HeroIllustration
import com.polyglot.academy.ui.designsystem.HeroKind
import com.polyglot.academy.ui.designsystem.PolyCard
import com.polyglot.academy.ui.designsystem.PolyglotTheme
import com.polyglot.academy.ui.designsystem.PrimaryButton
import com.polyglot.academy.ui.designsystem.QuietButton
import com.polyglot.academy.ui.designsystem.StateMessage
import com.polyglot.academy.ui.feature.lesson.Answer
import com.polyglot.academy.ui.feature.lesson.ExerciseContext
import com.polyglot.academy.ui.feature.lesson.ExerciseView
import com.polyglot.academy.ui.i18n.K
import com.polyglot.academy.ui.i18n.LocalStrings
import com.polyglot.academy.ui.navigation.Route
import kotlinx.coroutines.launch

/** A short session on one weak topic, built from the course's own exercises (ADVISORY_BOARD REC-011). */
@Composable
fun WeakSpotScreen(topicKey: String) {
    val app = LocalApp.current
    val s = LocalStrings.current
    val lang = app.profile.activeLearningLanguage
    val loader = rememberLoader(lang, topicKey) {
        app.services.weakness.topic(lang, topicKey) to app.services.weakness.session(lang, topicKey)
    }
    ScrollScreen(s[K.WEAK_SCREEN_TITLE]) {
        LoadContent(loader) { (topic, items) -> WeakSpotSession(topic, items, lang) }
    }
}

@Composable
private fun WeakSpotSession(topic: WeakTopic?, items: List<Exercise>, lang: LanguageCode) {
    val app = LocalApp.current
    val s = LocalStrings.current
    val c = PolyglotTheme.colors
    val scope = rememberCoroutineScope()
    val speaker = rememberSpeaker(s)
    val explain = explainFor(lang, app.profile.explanationLanguage)
    var index by remember(items) { mutableIntStateOf(0) }
    var correct by remember(items) { mutableIntStateOf(0) }
    var last by remember(items) { mutableStateOf<Answer?>(null) }
    if (topic == null || items.isEmpty()) {
        StateMessage(s[K.WEAK_SCREEN_TITLE], s[K.WEAK_EMPTY], action = s[K.WEAK_BACK], onAction = { app.nav.pop() })
        return
    }
    Text(topic.title.forLanguage(explain), style = MaterialTheme.typography.titleLarge)
    if (index >= items.size) {
        LaunchedEffect(topic.key) { app.services.weakness.finished(topic.key) }
        StateMessage(s.f(K.WEAK_DONE, correct, items.size), s[K.WEAK_DONE_NOTE],
            illustration = { HeroIllustration(HeroKind.SUCCESS, s[K.ILLUSTRATION], size = 140.dp) },
            action = s[K.WEAK_BACK], onAction = { app.nav.pop() })
        return
    }
    if (index == 0 && last == null) {
        Text(s[K.WEAK_INTRO], style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
        topic.grammarTopicId?.let { id -> QuietButton(s[K.WEAK_READ_RULE], { app.nav.push(Route.GrammarTopic(id)) }) }
    }
    Text(s.f(K.WEAK_PROGRESS, index + 1, items.size), style = MaterialTheme.typography.labelLarge, color = c.textSecondary)
    val item = items[index]
    val ctx = ExerciseContext(lang, explain, speaker, hintsAvailable = false, showReading = true, traditional = false)
    PolyCard {
        key(index) {
            ExerciseView(item, ctx, last != null) { a ->
                last = a
                if (a.outcome.correct) correct++
                scope.launch { app.services.study.recordExercise(lang, null, item, a.outcome, a.userAnswer, 0, a.hintsUsed, a.promptText) }
            }
        }
    }
    last?.let { a ->
        FeedbackPanel(a.outcome.correct, s[if (a.outcome.correct) K.FEEDBACK_CORRECT else K.FEEDBACK_INCORRECT],
            if (a.outcome.correct) null else s.f(K.FEEDBACK_ANSWER_WAS, a.outcome.expected))
        item.explanation?.let { Text(it.forLanguage(explain), style = MaterialTheme.typography.bodyMedium, color = c.textSecondary) }
        PrimaryButton(s[K.WEAK_NEXT], { index++; last = null }, Modifier.fillMaxWidth())
    }
}
