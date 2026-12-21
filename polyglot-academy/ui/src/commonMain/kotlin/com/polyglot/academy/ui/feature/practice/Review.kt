package com.polyglot.academy.ui.feature.practice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.Subject
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Luggage
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Spellcheck
import androidx.compose.material.icons.filled.TheaterComedy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.polyglot.academy.core.model.LanguageCode
import com.polyglot.academy.core.model.RecallRating
import com.polyglot.academy.core.model.SessionKind
import com.polyglot.academy.core.model.StudySession
import com.polyglot.academy.core.service.ReviewCard
import com.polyglot.academy.ui.app.LoadContent
import com.polyglot.academy.ui.app.LocalApp
import com.polyglot.academy.ui.app.ScrollScreen
import com.polyglot.academy.ui.app.rememberLoader
import com.polyglot.academy.ui.app.rememberSpeaker
import com.polyglot.academy.ui.designsystem.AudioButton
import com.polyglot.academy.ui.designsystem.Banner
import com.polyglot.academy.ui.designsystem.ConfirmDialog
import com.polyglot.academy.ui.designsystem.QuietButton
import com.polyglot.academy.ui.designsystem.BannerKind
import com.polyglot.academy.ui.designsystem.HeroIllustration
import com.polyglot.academy.ui.designsystem.HeroKind
import com.polyglot.academy.ui.designsystem.IconBadge
import com.polyglot.academy.ui.designsystem.LearningText
import com.polyglot.academy.ui.designsystem.Pill
import com.polyglot.academy.ui.designsystem.PolyCard
import com.polyglot.academy.ui.designsystem.PolyglotTheme
import com.polyglot.academy.ui.designsystem.PrimaryButton
import com.polyglot.academy.ui.designsystem.SecondaryButton
import com.polyglot.academy.ui.designsystem.StateMessage
import com.polyglot.academy.ui.i18n.K
import com.polyglot.academy.ui.i18n.Labels
import com.polyglot.academy.ui.i18n.LocalStrings
import com.polyglot.academy.ui.navigation.PracticeGroup
import com.polyglot.academy.ui.navigation.Route
import com.polyglot.academy.ui.navigation.Tab
import kotlinx.coroutines.launch
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import com.polyglot.academy.ui.designsystem.BottomActionBar
import com.polyglot.academy.ui.designsystem.ContentColumn
import com.polyglot.academy.ui.designsystem.MotionToken
import com.polyglot.academy.ui.designsystem.STACK_ACTIONS_FONT_SCALE
import com.polyglot.academy.ui.designsystem.ScreenScaffold
import com.polyglot.academy.ui.designsystem.StatusKind
import com.polyglot.academy.ui.designsystem.StickyActions
import com.polyglot.academy.ui.designsystem.VerdictBar
import com.polyglot.academy.ui.feature.lesson.ExerciseActionSlot
import com.polyglot.academy.ui.feature.lesson.LocalExerciseActions
import com.polyglot.academy.ui.feature.lesson.PinTo

/** One way to practise: its name, what it is, an icon and where it opens. */
internal class PracticeEntry(val title: K, val subtitle: K, val icon: ImageVector, val route: Route)

/** The exercises for a skill in this language. All but the AI ones work without a key. */
internal fun practiceEntries(group: PracticeGroup, language: LanguageCode): List<PracticeEntry> = when (group) {
    PracticeGroup.WORDS -> listOf(
        PracticeEntry(K.PRACTICE_WORDLISTS, K.PRACTICE_WORDLISTS_SUB, Icons.Filled.FormatListNumbered, Route.WordLevels),
        PracticeEntry(K.PRACTICE_VOCAB, K.PRACTICE_VOCAB_SUB, Icons.Filled.AutoStories, Route.Vocabulary),
        PracticeEntry(K.PRACTICE_PHRASEBOOK, K.PRACTICE_PHRASEBOOK_SUB, Icons.Filled.Luggage, Route.Phrasebook),
    )
    PracticeGroup.LISTENING -> listOf(
        PracticeEntry(K.PRACTICE_SENT_LISTEN, K.PRACTICE_SENT_LISTEN_SUB, Icons.Filled.Hearing, Route.SentenceListening),
        PracticeEntry(K.PRACTICE_LISTENING, K.PRACTICE_LISTENING_SUB, Icons.Filled.Keyboard, Route.Listening),
        PracticeEntry(K.PRACTICE_SPEED, K.PRACTICE_SPEED_SUB, Icons.Filled.Speed, Route.SpeedDrill),
    )
    PracticeGroup.SPEAKING -> buildList {
        add(PracticeEntry(K.PRACTICE_GUIDED, K.PRACTICE_GUIDED_SUB, Icons.Filled.RecordVoiceOver, Route.GuidedDialogue))
        add(PracticeEntry(K.PRACTICE_SCENARIOS, K.PRACTICE_SCENARIOS_SUB, Icons.Filled.TheaterComedy, Route.Scenarios))
        add(PracticeEntry(K.PRACTICE_SPEAKING, K.PRACTICE_SPEAKING_SUB, Icons.Filled.Flag, Route.SpeakingPath))
        add(PracticeEntry(K.PRACTICE_PRONUNCIATION, K.PRACTICE_PRONUNCIATION_SUB, Icons.Filled.Mic, Route.Pronunciation))
        if (language == LanguageCode.MANDARIN) add(PracticeEntry(K.PRACTICE_TONES, K.PRACTICE_TONES_SUB, Icons.Filled.MusicNote, Route.Tones))
    }
    PracticeGroup.READING -> listOf(PracticeEntry(K.PRACTICE_READING, K.PRACTICE_READING_SUB, Icons.AutoMirrored.Filled.MenuBook, Route.Reading))
    PracticeGroup.WRITING -> buildList {
        add(PracticeEntry(K.PRACTICE_SENT_WRITE, K.PRACTICE_SENT_WRITE_SUB, Icons.AutoMirrored.Filled.Subject, Route.SentenceWriting))
        add(PracticeEntry(K.PRACTICE_WRITING, K.PRACTICE_WRITING_SUB, Icons.Filled.Edit, Route.Writing))
        if (language == LanguageCode.MANDARIN) add(PracticeEntry(K.PRACTICE_CHARS, K.PRACTICE_CHARS_SUB, Icons.Filled.Draw, Route.Characters))
        if (com.polyglot.academy.core.arabic.ArabicLetters.supports(language)) add(PracticeEntry(K.PRACTICE_LETTERS, K.PRACTICE_LETTERS_SUB, Icons.Filled.Draw, Route.Letters))
    }
    PracticeGroup.GRAMMAR -> listOf(
        PracticeEntry(K.PRACTICE_GRAMMAR, K.PRACTICE_GRAMMAR_SUB, Icons.Filled.Spellcheck, Route.Grammar),
        PracticeEntry(K.PRACTICE_MISTAKES, K.PRACTICE_MISTAKES_SUB, Icons.Filled.ReportProblem, Route.Mistakes),
    )
}

/** What the Practice tab lists: the due reviews, then one card per skill. A skill with a single exercise opens it directly. */
internal fun practiceRoot(language: LanguageCode): List<PracticeEntry> =
    listOf(PracticeEntry(K.PRACTICE_REVIEW, K.PRACTICE_REVIEW_SUB, Icons.Filled.Replay, Route.Review)) + PracticeGroup.entries.map { g ->
        practiceEntries(g, language).singleOrNull() ?: PracticeEntry(groupTitle(g), K.valueOf("PRACTICE_GROUP_${g.name}_SUB"), when (g) {
            PracticeGroup.WORDS -> Icons.Filled.FormatListNumbered
            PracticeGroup.LISTENING -> Icons.Filled.Hearing
            PracticeGroup.SPEAKING -> Icons.Filled.RecordVoiceOver
            PracticeGroup.READING -> Icons.AutoMirrored.Filled.MenuBook
            PracticeGroup.WRITING -> Icons.Filled.Edit
            PracticeGroup.GRAMMAR -> Icons.Filled.Spellcheck
        }, Route.Practice(g))
    }

private fun groupTitle(g: PracticeGroup): K = if (g == PracticeGroup.READING) K.PRACTICE_READING else K.valueOf("PRACTICE_GROUP_${g.name}")

@Composable
fun PracticeScreen() {
    val app = LocalApp.current
    val s = LocalStrings.current
    val c = PolyglotTheme.colors
    val language = app.profile.activeLearningLanguage
    ScrollScreen(s[K.PRACTICE_TITLE], showBack = false, tab = Tab.PRACTICE) {
        Text(Labels.language(s, language), style = MaterialTheme.typography.bodyLarge, color = c.textSecondary)
        practiceRoot(language).forEach { e -> HubRow(s[e.title], s[e.subtitle], e.icon, c.primary) { app.nav.push(e.route) } }
        QuietButton(s[K.PRACTICE_RELAX], { app.nav.push(Route.Relax) })
    }
}

/** The exercises for one skill (UX-11). */
@Composable
fun PracticeGroupScreen(group: PracticeGroup) {
    val app = LocalApp.current
    val s = LocalStrings.current
    ScrollScreen(s[groupTitle(group)]) {
        practiceEntries(group, app.profile.activeLearningLanguage).forEach { e ->
            HubRow(s[e.title], s[e.subtitle], e.icon, PolyglotTheme.colors.primary) { app.nav.push(e.route) }
        }
    }
}

@Composable
internal fun HubRow(title: String, subtitle: String, icon: ImageVector, tint: Color, onClick: () -> Unit) {
    val c = PolyglotTheme.colors
    PolyCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(icon, tint, tint.copy(alpha = 0.14f))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
            }
        }
    }
}

@Composable
fun ReviewScreen() {
    val app = LocalApp.current
    val s = LocalStrings.current
    val lang = app.profile.activeLearningLanguage
    val loader = rememberLoader(lang) { app.services.reviews.dueQueue(lang) }
    ReviewScaffold(s[K.REVIEW_TITLE]) { chrome -> LoadContent(loader) { queue -> ReviewSession(queue, lang, chrome) } }
}

/** A screen of cards answered one by one: progress at the top, the card's actions pinned at the bottom. */
@Composable
private fun ReviewScaffold(title: String, content: @Composable ColumnScope.(ReviewChrome) -> Unit) {
    val app = LocalApp.current
    val s = LocalStrings.current
    val chrome = remember { ReviewChrome() }
    CompositionLocalProvider(LocalExerciseActions provides chrome.exercise) {
        ScreenScaffold(title, onBack = { app.nav.pop() }, backLabel = s[K.BACK], actions = { chrome.menu.content?.invoke() }, bottomBar = {
            // The answer's buttons stay under the thumb and above the keyboard, however long the card is (UX-12).
            Column(Modifier.fillMaxWidth().imePadding()) {
                val bar = chrome.bar.content
                val exercise = chrome.exercise.content
                if (bar != null) bar() else if (exercise != null) BottomActionBar { exercise() }
            }
        }) { padding ->
            Column(Modifier.fillMaxSize().padding(padding)) {
                chrome.progress?.let { ReviewProgress(it) }
                Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
                    ContentColumn(padding = PaddingValues(top = 4.dp, bottom = 24.dp)) { content(chrome) }
                }
            }
        }
    }
}

/** The fixed parts of the review screen, which the card on show fills in: its actions, its menu and the progress. */
private class ReviewChrome {
    val bar = ExerciseActionSlot()
    val exercise = ExerciseActionSlot()
    val menu = ExerciseActionSlot()
    /** The place of the card on show (from 0) and how many there are. */
    var progress by mutableStateOf<Pair<Int, Int>?>(null)
}

@Composable
private fun ReviewProgress(progress: Pair<Int, Int>) {
    val s = LocalStrings.current
    val c = PolyglotTheme.colors
    val (position, total) = progress
    val left = s.plural(K.REVIEW_DUE_COUNT, total - position)
    val shown by animateFloatAsState(position.toFloat() / total, PolyglotTheme.motion.tween(MotionToken.MEDIUM), label = "review progress")
    ContentColumn(padding = PaddingValues(bottom = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LinearProgressIndicator(
                progress = { shown },
                modifier = Modifier.weight(1f).height(10.dp).clip(RoundedCornerShape(5.dp)).semantics { contentDescription = left },
                color = c.primary, trackColor = c.progressTrack, drawStopIndicator = {},
            )
            Text("${position + 1}/$total", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 12.dp))
        }
    }
}

/** A word recalled from its meaning. The app checks the answer, so the schedule rests on what the learner produced. */
@Composable
private fun WordRecall(card: ReviewCard, lang: LanguageCode, others: List<String>, speaker: com.polyglot.academy.ui.app.Speaker, chrome: ReviewChrome, onDone: (RecallRating) -> Unit) {
    val app = LocalApp.current
    val s = LocalStrings.current
    val c = PolyglotTheme.colors
    val scope = rememberCoroutineScope()
    val enrollment = app.profile.enrollment(lang)
    var text by remember { mutableStateOf("") }
    var check by remember { mutableStateOf<com.polyglot.academy.core.learning.AnswerCheck?>(null) }
    var gaveUp by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<K?>(null) }
    PolyCard {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(s[K.REVIEW_RECALL_PROMPT], style = MaterialTheme.typography.labelLarge, color = c.textSecondary)
            // The same language lessons explain words in, which can differ from the interface language.
            Text(card.back.forLanguage(explainFor(lang, app.profile.explanationLanguage)), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        }
    }
    val result = check
    if (result == null && !gaveUp) {
        fun submit() {
            val r = com.polyglot.academy.core.learning.AnswerChecker.check(text, card.recallAnswers)
            when (r.verdict) {
                com.polyglot.academy.core.learning.AnswerVerdict.EMPTY -> problem = K.FEEDBACK_EMPTY
                com.polyglot.academy.core.learning.AnswerVerdict.WRONG_KEYBOARD -> problem = K.FEEDBACK_KEYBOARD
                else -> check = r
            }
        }
        com.polyglot.academy.ui.feature.lesson.RecallInput(text, { text = it; problem = null }, lang, card.front, others, card.state.itemId,
            supporting = problem?.let { s[it] }, isError = problem != null, onSubmit = ::submit)
        PinTo(chrome.bar) { StickyActions(s[K.CHECK], ::submit, secondary = s[K.REVIEW_DONT_KNOW], onSecondary = { gaveUp = true }) }
        return
    }
    val correct = result?.isCorrect == true
    val title = when {
        result == null -> s[K.REVIEW_HERE_IT_IS]
        correct -> s[K.FEEDBACK_CORRECT]
        result.verdict == com.polyglot.academy.core.learning.AnswerVerdict.ALMOST -> s[K.FEEDBACK_ALMOST]
        else -> s[K.FEEDBACK_INCORRECT]
    }
    val kind = when {
        result == null -> StatusKind.INFO
        correct -> StatusKind.SUCCESS
        result.verdict == com.polyglot.academy.core.learning.AnswerVerdict.ALMOST -> StatusKind.WARNING
        else -> StatusKind.ERROR
    }
    PolyCard {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val front = if (enrollment?.useTraditionalCharacters == true) card.vocabulary?.traditional ?: card.front else card.front
            LearningText(front, lang, reading = if (enrollment?.showTransliteration != false) card.pronunciation else null, textAlign = TextAlign.Center,
                style = if (lang == LanguageCode.MANDARIN) PolyglotTheme.learning.hanzi else PolyglotTheme.learning.term)
            AudioButton(s[K.PLAY_AUDIO], { speaker.toggle(card.front, lang) }, playing = speaker.playingText == card.front)
            card.example?.let { LearningText(it, lang, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center) }
        }
    }
    // The checker can wrongly reject a valid answer, and no one else can catch it: the learner can overrule it, and the report keeps a count.
    val overrule: () -> Unit = {
        scope.launch {
            app.services.contentReports.report(lang, card.state.itemId, "${card.front} ← $text", com.polyglot.academy.core.model.ContentIssue.AMBIGUOUS_ANSWER, "Answer marked wrong; learner says it was right")
            onDone(RecallRating.GOOD)
        }
    }
    PinTo(chrome.bar) {
        VerdictBar(kind, title, s[K.CONTINUE], { onDone(result?.let(com.polyglot.academy.core.learning.Recall::rating) ?: RecallRating.AGAIN) },
            secondary = if (result != null && !correct) s[K.REVIEW_I_WAS_RIGHT] else null, onSecondary = overrule, cue = true)
    }
    com.polyglot.academy.ui.feature.common.ReportContentButton(lang, card.state.itemId, "${card.front} — ${s.gloss(card.back)}")
}

/** A grammar or sentence item from an earlier lesson, answered again and checked the same way. */
@Composable
private fun SentenceReview(card: ReviewCard, exercise: com.polyglot.academy.core.model.Exercise, lang: LanguageCode, speaker: com.polyglot.academy.ui.app.Speaker, chrome: ReviewChrome, onDone: (RecallRating) -> Unit) {
    val app = LocalApp.current
    val s = LocalStrings.current
    var last by remember { mutableStateOf<com.polyglot.academy.ui.feature.lesson.Answer?>(null) }
    val ctx = com.polyglot.academy.ui.feature.lesson.ExerciseContext(lang, explainFor(lang, app.profile.explanationLanguage), speaker, false,
        app.profile.enrollment(lang)?.showTransliteration != false, app.profile.enrollment(lang)?.useTraditionalCharacters == true)
    com.polyglot.academy.ui.feature.lesson.ExerciseView(exercise, ctx, last != null) { last = it }
    last?.let { a ->
        val outcome = a.outcome
        val explanation = exercise.explanation?.forLanguage(ctx.explain)
        val why: (@Composable ColumnScope.() -> Unit)? = if (explanation == null) null else { { com.polyglot.academy.ui.feature.lesson.ExplanationRow(explanation) } }
        PinTo(chrome.bar) {
            VerdictBar(if (outcome.correct) StatusKind.SUCCESS else StatusKind.ERROR, s[if (outcome.correct) K.FEEDBACK_CORRECT else K.FEEDBACK_INCORRECT], s[K.CONTINUE], {
                onDone(outcome.note?.let(com.polyglot.academy.core.learning.Recall::rating) ?: if (outcome.correct) RecallRating.GOOD else RecallRating.AGAIN)
            }, detail = outcome.expected.takeIf { it.isNotBlank() && !outcome.correct }?.let { s.f(K.FEEDBACK_ANSWER_WAS, it) },
                whyLabel = s[K.EXPLANATION], why = why, openLabel = s[K.STATE_OPEN], closedLabel = s[K.STATE_CLOSED], cue = true)
        }
        com.polyglot.academy.ui.feature.common.ReportContentButton(lang, exercise.id, a.promptText.ifBlank { exercise.id })
    }
}

/** How the learner rates a saved phrase: four buttons in a row, or two by two on a narrow phone or with large text. */
@Composable
private fun RatingBar(card: ReviewCard, onRate: (RecallRating) -> Unit) {
    val app = LocalApp.current
    val s = LocalStrings.current
    val c = PolyglotTheme.colors
    val preview = remember(card) { app.services.reviews.preview(card) }
    BottomActionBar {
        Text(s[K.REVIEW_RATE], style = MaterialTheme.typography.titleSmall)
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val perRow = if (maxWidth < 400.dp || LocalDensity.current.fontScale >= STACK_ACTIONS_FONT_SCALE) 2 else 4
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                RecallRating.entries.chunked(perRow).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { r ->
                            val label = s[K.valueOf("RATING_${r.name}")]
                            val interval = Labels.duration(s, preview.getValue(r))
                            val color = when (r) { RecallRating.AGAIN -> c.error; RecallRating.HARD -> c.warning; RecallRating.GOOD -> c.primary; RecallRating.EASY -> c.success }
                            Button(
                                onClick = { onRate(r) },
                                modifier = Modifier.weight(1f).heightIn(min = 56.dp).semantics { contentDescription = s.f(K.RATING_DESC, label, interval) },
                                colors = ButtonDefaults.buttonColors(containerColor = color.copy(alpha = 0.15f), contentColor = c.textPrimary),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(label, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
                                    Text(interval, style = MaterialTheme.typography.labelSmall, color = c.textSecondary, textAlign = TextAlign.Center)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** What the learner can do with the card besides answering it: let it wait, or take it out of the reviews. */
@Composable
private fun ReviewMenu(onPostpone: (Int) -> Unit, onRemove: () -> Unit) {
    val s = LocalStrings.current
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) { Icon(Icons.Filled.MoreVert, s[K.REVIEW_OPTIONS]) }
        DropdownMenu(open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text(s[K.REVIEW_POSTPONE_DAY]) }, onClick = { open = false; onPostpone(1) })
            DropdownMenuItem(text = { Text(s[K.REVIEW_POSTPONE_WEEK]) }, onClick = { open = false; onPostpone(7) })
            DropdownMenuItem(text = { Text(s[K.REVIEW_REMOVE], color = PolyglotTheme.colors.error) }, onClick = { open = false; onRemove() })
        }
    }
}

@Composable
private fun ReviewSession(queue: List<ReviewCard>, lang: LanguageCode, chrome: ReviewChrome) {
    val app = LocalApp.current
    val s = LocalStrings.current
    val c = PolyglotTheme.colors
    val scope = rememberCoroutineScope()
    val speaker = rememberSpeaker(s)
    var cards by remember(queue) { mutableStateOf(queue) }
    var position by remember(queue) { mutableIntStateOf(0) }
    var revealed by remember(queue) { mutableStateOf(false) }
    var reviewed by remember(queue) { mutableIntStateOf(0) }
    var remembered by remember(queue) { mutableIntStateOf(0) }
    var session by remember { mutableStateOf<StudySession?>(null) }
    var shownAt by remember { mutableStateOf(app.services.clock.nowMillis()) }
    val enrollment = app.profile.enrollment(lang)

    if (queue.isEmpty()) {
        StateMessage(s[K.REVIEW_EMPTY_TITLE], s[K.REVIEW_EMPTY_BODY], illustration = { HeroIllustration(HeroKind.REVIEW_DONE, s[K.ILLUSTRATION], size = 140.dp) },
            action = s[K.SUMMARY_HOME], onAction = { app.nav.home() })
        Text(s[K.REVIEW_HOW], style = MaterialTheme.typography.bodySmall, color = c.textSecondary, textAlign = TextAlign.Center)
        return
    }
    if (position >= cards.size) {
        StateMessage(s[K.REVIEW_DONE_TITLE], s.plural(K.REVIEW_DONE_BODY, reviewed), illustration = { HeroIllustration(HeroKind.SUCCESS, s[K.ILLUSTRATION], size = 140.dp) },
            action = s[K.SUMMARY_HOME], onAction = { app.nav.home() })
        return
    }
    val card = cards[position]
    val total = cards.size
    DisposableEffect(position, total) { chrome.progress = position to total; onDispose { chrome.progress = null } }
    if (card.state.isLeech) Banner(BannerKind.INFO, s[K.REVIEW_LEECH])
    fun finish(r: RecallRating) {
        scope.launch {
            if (session == null) session = app.services.study.startSession(lang, SessionKind.REVIEW, null)
            val (newState, _) = app.services.reviews.rate(card, r, app.services.clock.nowMillis() - shownAt)
            reviewed++
            if (r != RecallRating.AGAIN) remembered++
            // Cards still in short learning steps come back later in the same session.
            if (r == RecallRating.AGAIN) cards = cards + card.copy(state = newState)
            session?.let { session = app.services.study.updateSession(it, reviewed, remembered, position + 1 >= cards.size, reviewed * 12) }
            position++; revealed = false; shownAt = app.services.clock.nowMillis()
        }
    }
    val exercise = card.exercise
    if (exercise != null) androidx.compose.runtime.key(position) { SentenceReview(card, exercise, lang, speaker, chrome, ::finish) }
    else if (card.recallAnswers.isNotEmpty()) {
        val others = remember(cards) { cards.map { it.front }.filter { it.isNotBlank() } }
        androidx.compose.runtime.key(position) { WordRecall(card, lang, others, speaker, chrome, ::finish) }
    }
    else { PolyCard(Modifier.heightIn(min = 240.dp)) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val front = if (enrollment?.useTraditionalCharacters == true) card.vocabulary?.traditional ?: card.front else card.front
            LearningText(front, lang, reading = if (revealed && enrollment?.showTransliteration != false) card.pronunciation else null, textAlign = TextAlign.Center,
                style = if (lang == LanguageCode.MANDARIN) PolyglotTheme.learning.hanzi else PolyglotTheme.learning.term)
            AudioButton(s[K.PLAY_AUDIO], { speaker.toggle(card.front, lang) }, playing = speaker.playingText == card.front)
            if (revealed) {
                Text(s.gloss(card.back), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                card.example?.let { LearningText(it, lang, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center) }
            }
        }
    }
    if (revealed) com.polyglot.academy.ui.feature.common.ReportContentButton(lang, card.state.itemId, "${card.front} — ${s.gloss(card.back)}")
    PinTo(chrome.bar) { if (!revealed) StickyActions(s[K.REVIEW_SHOW], { revealed = true }) else RatingBar(card, ::finish) }
    }
    // The learner decides: an item can wait a day or a week, or leave the reviews altogether.
    var confirmRemove by remember(card) { mutableStateOf(false) }
    fun skip() { position++; revealed = false; shownAt = app.services.clock.nowMillis() }
    PinTo(chrome.menu) {
        ReviewMenu(onPostpone = { days -> scope.launch { app.services.reviews.postpone(card.state.itemId, days); skip() } }, onRemove = { confirmRemove = true })
    }
    if (confirmRemove) ConfirmDialog(s[K.REVIEW_REMOVE_TITLE], s[K.REVIEW_REMOVE_BODY], s[K.REVIEW_REMOVE], s[K.CANCEL],
        onConfirm = { confirmRemove = false; scope.launch { app.services.reviews.remove(card.state.itemId); skip() } },
        onDismiss = { confirmRemove = false }, destructive = true)
    // Said once, on the first card of the session.
    if (position == 0) Text(s[K.REVIEW_HOW], style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
}

@Composable
fun MistakesScreen() {
    val app = LocalApp.current
    val s = LocalStrings.current
    val c = PolyglotTheme.colors
    val scope = rememberCoroutineScope()
    val lang = app.profile.activeLearningLanguage
    val mistakes by remember(lang) { app.services.store.mistakes(lang) }.collectAsState(null)
    var showResolved by remember { mutableStateOf(false) }
    ScrollScreen(s[K.MISTAKES_TITLE]) {
        val list = mistakes
        if (list == null) { com.polyglot.academy.ui.designsystem.LoadingPlaceholder(s[K.LOADING]); return@ScrollScreen }
        val open = list.filter { !it.resolved }
        if (open.isEmpty()) StateMessage(s[K.MISTAKES_EMPTY_TITLE], s[K.MISTAKES_EMPTY_BODY], illustration = { HeroIllustration(HeroKind.REVIEW_DONE, s[K.ILLUSTRATION], size = 120.dp) })
        open.sortedByDescending { it.occurrences }.forEach { m ->
            PolyCard {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill(Labels.skill(s, m.skill)); Pill(Labels.severity(s, m.severity)); Pill(s.plural(K.MISTAKE_TIMES, m.occurrences))
                }
                LearningText(m.prompt, lang, style = MaterialTheme.typography.titleMedium)
                Text(s.f(K.MISTAKE_YOURS, m.userAnswer), style = MaterialTheme.typography.bodyMedium, color = c.error)
                Text(s.f(K.MISTAKE_CORRECT, m.correctAnswer), style = MaterialTheme.typography.bodyMedium, color = c.success)
                m.explanation?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = c.textSecondary) }
                SecondaryButton(s[K.MISTAKE_RESOLVE], { scope.launch { app.services.store.resolveMistake(m.id) } })
            }
        }
        if (list.any { it.resolved }) QuietButton(s[K.MISTAKES_SHOW_RESOLVED], { showResolved = !showResolved })
        if (showResolved) list.filter { it.resolved }.forEach { m ->
            PolyCard { Text("${m.prompt} → ${m.correctAnswer}", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary); Text(s[K.MISTAKE_RESOLVED], style = MaterialTheme.typography.labelSmall) }
        }
    }
}

/**
 * A weekly retention check (ADVISORY_BOARD REC-004): a few words learned a week or more ago, each written from
 * its meaning. Every answer is also an ordinary review of the word.
 */
@Composable
fun RetentionCheckScreen() {
    val app = LocalApp.current
    val s = LocalStrings.current
    val lang = app.profile.activeLearningLanguage
    val loader = rememberLoader(lang) { app.services.retention.build(lang) }
    ReviewScaffold(s[K.RETCHECK_SCREEN_TITLE]) { chrome -> LoadContent(loader) { items -> RetentionSession(items, lang, chrome) } }
}

@Composable
private fun RetentionSession(items: List<com.polyglot.academy.core.service.RetentionCard>, lang: LanguageCode, chrome: ReviewChrome) {
    val app = LocalApp.current
    val s = LocalStrings.current
    val c = PolyglotTheme.colors
    val scope = rememberCoroutineScope()
    val speaker = rememberSpeaker(s)
    var position by remember(items) { mutableIntStateOf(0) }
    var remembered by remember(items) { mutableIntStateOf(0) }
    var shownAt by remember(items) { mutableStateOf(app.services.clock.nowMillis()) }
    if (items.isEmpty()) {
        StateMessage(s[K.RETCHECK_SCREEN_TITLE], s[K.RETCHECK_NOT_READY], action = s[K.RETCHECK_BACK], onAction = { app.nav.pop() })
        return
    }
    if (position >= items.size) {
        StateMessage(s.f(K.RETCHECK_DONE, remembered, items.size), s[K.RETCHECK_DONE_NOTE],
            illustration = { HeroIllustration(HeroKind.SUCCESS, s[K.ILLUSTRATION], size = 140.dp) },
            action = s[K.RETCHECK_BACK], onAction = { app.nav.pop() })
        return
    }
    val item = items[position]
    Text(s.f(K.RETCHECK_PROGRESS, position + 1, items.size), style = MaterialTheme.typography.labelLarge, color = c.textSecondary)
    val others = remember(items) { items.map { it.card.front }.filter { it.isNotBlank() } }
    androidx.compose.runtime.key(position) {
        WordRecall(item.card, lang, others, speaker, chrome) { r ->
            scope.launch {
                app.services.retention.answer(item, r, app.services.clock.nowMillis() - shownAt)
                if (r != RecallRating.AGAIN) remembered++
                position++; shownAt = app.services.clock.nowMillis()
            }
        }
    }
}
