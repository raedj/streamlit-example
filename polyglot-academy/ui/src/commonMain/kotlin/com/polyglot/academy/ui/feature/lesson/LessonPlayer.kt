package com.polyglot.academy.ui.feature.lesson

import com.polyglot.academy.ui.designsystem.StepTransition
import com.polyglot.academy.ui.designsystem.PolyIcons
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.polyglot.academy.core.content.Curriculum
import com.polyglot.academy.core.content.WordLessons
import com.polyglot.academy.core.learning.AnswerVerdict
import com.polyglot.academy.core.learning.DifficultyAdjuster
import com.polyglot.academy.core.learning.DifficultyReason
import com.polyglot.academy.core.model.Exercise
import com.polyglot.academy.core.model.LanguageCode
import com.polyglot.academy.core.model.Languages
import com.polyglot.academy.core.model.Lesson
import com.polyglot.academy.core.model.needsAudio
import com.polyglot.academy.core.service.StudyService
import com.polyglot.academy.core.model.SessionKind
import com.polyglot.academy.core.model.StudySession
import com.polyglot.academy.core.learning.AnswerChecker
import com.polyglot.academy.ui.app.LocalApp
import com.polyglot.academy.ui.app.PlatformBackHandler
import com.polyglot.academy.ui.app.rememberSpeaker
import com.polyglot.academy.ui.designsystem.TwoPane
import com.polyglot.academy.ui.designsystem.Banner
import com.polyglot.academy.ui.designsystem.BannerKind
import com.polyglot.academy.ui.designsystem.ChipGroup
import com.polyglot.academy.ui.designsystem.ConfirmDialog
import com.polyglot.academy.ui.designsystem.QuietButton
import com.polyglot.academy.ui.designsystem.ContentColumn
import com.polyglot.academy.ui.designsystem.FeedbackPanel
import com.polyglot.academy.ui.designsystem.HeroIllustration
import com.polyglot.academy.ui.designsystem.HeroKind
import com.polyglot.academy.ui.designsystem.LoadingPlaceholder
import com.polyglot.academy.ui.designsystem.PolyCard
import com.polyglot.academy.ui.designsystem.PolyglotTheme
import com.polyglot.academy.ui.designsystem.PrimaryButton
import com.polyglot.academy.ui.designsystem.ProgressRing
import com.polyglot.academy.ui.designsystem.SecondaryButton
import com.polyglot.academy.ui.designsystem.StateMessage
import com.polyglot.academy.ui.designsystem.StatusKind
import com.polyglot.academy.ui.designsystem.VerdictBar
import com.polyglot.academy.ui.designsystem.ExpandableSection
import com.polyglot.academy.ui.designsystem.StatusChip
import com.polyglot.academy.ui.i18n.K
import com.polyglot.academy.ui.i18n.Labels
import com.polyglot.academy.ui.i18n.LocalStrings
import com.polyglot.academy.ui.navigation.Route
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private data class Summary(
    val score: Double, val correct: Int, val total: Int, val newWords: Int, val unlocked: List<String>, val seconds: Int, val next: Lesson?,
    /** Exercises answered wrongly on the first try in this sitting, in lesson order, with that first answer. */
    val mistakes: List<Pair<Exercise, Answer>> = emptyList(),
)

@Composable
fun LessonPlayerScreen(lessonId: String, restart: Boolean) {
    // "Practice again" keeps the same route, so a fresh key is what resets every piece of player state.
    var attempt by rememberSaveable(lessonId) { mutableIntStateOf(0) }
    val app = LocalApp.current
    val s = LocalStrings.current
    // Word-list lessons are generated from a 3000-word list, so they are built off the main thread.
    val generated = WordLessons.isWordLesson(lessonId)
    val lesson = if (generated) produceState<Lesson?>(null, lessonId) { value = WordLessons.load(lessonId) }.value
        else remember(lessonId) { Curriculum.lesson(lessonId) }
    if (lesson == null) {
        if (generated && WordLessons.parse(lessonId) != null) ContentColumn(padding = PaddingValues(top = 48.dp)) { LoadingPlaceholder(s[K.LOADING]) }
        else StateMessage(s[K.ERROR_TITLE], s[K.LESSON_NOT_FOUND], action = s[K.BACK], onAction = { app.nav.pop() })
        return
    }
    key(attempt) { LessonPlayer(lesson, restart || attempt > 0, onRetry = { attempt++ }) }
}

@Composable
private fun LessonPlayer(lesson: Lesson, restart: Boolean, onRetry: () -> Unit) {
    val app = LocalApp.current
    val s = LocalStrings.current
    val lessonId = lesson.id
    val services = app.services
    val scope = rememberCoroutineScope()
    val speaker = rememberSpeaker(s)
    val enrollment = app.profile.enrollment(lesson.language)
    val explain = app.profile.explanationLanguage.takeIf { it != lesson.language } ?: if (lesson.language == LanguageCode.ENGLISH) LanguageCode.ARABIC else LanguageCode.ENGLISH

    var index by rememberSaveable(lessonId) { mutableIntStateOf(-1) }
    // The furthest exercise reached. Going back below it revisits exercises: they can be answered again for
    // practice, but the first answer keeps the score and the review schedule is not touched a second time.
    var furthest by rememberSaveable(lessonId) { mutableIntStateOf(-1) }
    // Not saveable on purpose: it must reset together with lastAnswer, otherwise the Continue button could disappear.
    var answered by remember(lessonId, index) { mutableStateOf(false) }
    var lastAnswer by remember(lessonId, index) { mutableStateOf<Answer?>(null) }
    // Bumped by "Try again" after a wrong answer, so the exercise starts fresh; the score keeps the first try.
    var attempt by remember(lessonId, index) { mutableIntStateOf(0) }
    val firstTry = remember(lessonId) { mutableStateMapOf<String, Double>() }
    // The first wrong answer of each exercise, for the summary and the round that practises them again.
    val mistakes = remember(lessonId) { mutableStateMapOf<String, Answer>() }
    var practisingMistakes by remember { mutableStateOf(false) }
    var hintsOn by rememberSaveable { mutableStateOf(app.settings.showHintsByDefault) }
    var adaptMessage by remember { mutableStateOf<K?>(null) }
    val adaptSeen = remember { mutableSetOf<K>() }
    var session by remember { mutableStateOf<StudySession?>(null) }
    var summary by remember { mutableStateOf<Summary?>(null) }
    var confirmExit by remember { mutableStateOf(false) }
    var shownAt by remember(index) { mutableStateOf(services.clock.nowMillis()) }
    // Known words whose reading the learner chose to hide (empty unless that setting is on).
    val hiddenReadings by androidx.compose.runtime.produceState(emptySet<String>(), lesson.language, enrollment?.hideReadingWhenKnown) {
        if (enrollment?.hideReadingWhenKnown == true) value = services.reviews.knownIds(lesson.language)
    }
    // Null until checked; false when the device has no text-to-speech voice for the lesson language.
    var voiceAvailable by remember { mutableStateOf<Boolean?>(null) }

    LaunchedEffect(lessonId) {
        val p = services.store.lessonProgress(lesson.language).first()[lesson.id]
        if (index < 0) index = if (restart) 0 else (p?.resumeIndex ?: 0).coerceIn(0, lesson.exercises.lastIndex)
        if (furthest < index) furthest = index
        // A resumed lesson is scored on the exercises answered before the interruption too.
        if (index > 0) services.study.resumedFirstTries(lesson, index).forEach { (id, score) -> if (id !in firstTry) firstTry[id] = score }
        voiceAvailable = services.platform.synthesizer.isLanguageAvailable(Languages.of(lesson.language).defaultVariant.localeTag)
        session = services.study.startSession(lesson.language, SessionKind.LESSON, lesson.id)
    }
    // Leaving mid-lesson keeps the resume point.
    DisposableEffect(lessonId) { onDispose { speaker.stop() } }

    fun exit() {
        // Written in the app's scope: this screen's scope ends with the pop below, possibly before the write (BUG-16).
        if (summary == null && index in 1..lesson.exercises.lastIndex) services.durable.launch { services.study.saveResumePoint(lesson, index) }
        app.nav.pop()
    }
    PlatformBackHandler(enabled = summary == null) { confirmExit = true }

    fun finish() = scope.launch {
        val gradable = lesson.exercises.filter { it.id in firstTry }
        val score = if (gradable.isEmpty()) 0.0 else gradable.sumOf { firstTry.getValue(it.id) } / gradable.size
        val stateBefore = services.store.states(lesson.language).first().map { it.itemId }.toSet()
        val unlocked = services.study.completeLesson(lesson, score)
        val newWords = lesson.vocabularyIds.count { it !in stateBefore }
        val started = session?.startedAtMillis ?: services.clock.nowMillis()
        val seconds = ((services.clock.nowMillis() - started) / 1000).toInt()
        session?.let { services.study.updateSession(it, gradable.size, gradable.count { g -> firstTry.getValue(g.id) >= 0.99 }, true, seconds) }
        val progress = services.store.lessonProgress(lesson.language).first()
        val next = WordLessons.parse(lesson.id)?.let { (lang, level, number) ->
            if (number < WordLessons.PER_LEVEL) WordLessons.load(WordLessons.id(lang, level, number + 1)) else null
        } ?: Curriculum.of(lesson.language).sequencer.nextLesson(enrollment?.startingLevel ?: lesson.level, progress)?.takeIf { it.id != lesson.id }
        summary = Summary(score, gradable.count { firstTry.getValue(it.id) >= 0.99 }, gradable.size, newWords, unlocked, seconds, next,
            lesson.exercises.mapNotNull { ex -> mistakes[ex.id]?.let { ex to it } })
    }

    fun advance() {
        adaptMessage = null
        if (index >= lesson.exercises.lastIndex) finish()
        else {
            index++
            if (index > furthest) { furthest = index; scope.launch { services.study.saveResumePoint(lesson, index) } }
        }
    }

    fun goBack() {
        if (index <= 0) return
        adaptMessage = null
        index--
    }

    /** True for an exercise the learner has already passed and came back to. */
    val revisiting = index in 0 until furthest

    fun onAnswer(ex: Exercise, a: Answer) {
        if (answered) return
        answered = true
        // Nothing was checked, so there is no verdict to show: go straight on.
        if (!a.outcome.counted) { advance(); return }
        lastAnswer = a
        if (revisiting) return
        // Without a voice a listening exercise is only a guess, so it is neither scored nor recorded.
        if (voiceAvailable == false && ex.needsAudio) return
        if (ex.id !in firstTry) {
            firstTry[ex.id] = StudyService.firstTryScore(a.outcome.correct, a.outcome.score)
            if (!a.outcome.correct) mistakes[ex.id] = a
        }
        scope.launch {
            services.study.recordExercise(lesson.language, lesson.id, ex, a.outcome, a.userAnswer, services.clock.nowMillis() - shownAt, a.hintsUsed, a.promptText)
            // Adapt hints and explanation depth from recent performance in this skill.
            val recent = services.store.recentAttempts(lesson.language, 16).filter { it.skill == ex.skill }
            val decision = DifficultyAdjuster.decide(ex.difficulty, recent, hintsPreferred = app.settings.showHintsByDefault)
            when (decision.reason) {
                DifficultyReason.STRUGGLING_RECENTLY -> { if (!hintsOn) adaptMessage = K.ADAPT_EASIER; hintsOn = true }
                DifficultyReason.STRONG_RECENT_PERFORMANCE -> { if (adaptSeen.add(K.ADAPT_HARDER)) adaptMessage = K.ADAPT_HARDER }
                else -> {}
            }
        }
    }

    if (confirmExit) ConfirmDialog(s[K.PLAYER_EXIT_TITLE], s[K.PLAYER_EXIT_BODY], s[K.PLAYER_EXIT_CONFIRM], s[K.PLAYER_STAY],
        onConfirm = { confirmExit = false; exit() }, onDismiss = { confirmExit = false })

    /** The verdict in words: its kind, title and the right answer or missing words, shared by the bar and the side pane. */
    fun verdictOf(a: Answer, ex: Exercise): Triple<StatusKind, String, String?> {
        val verdict = a.outcome.note?.verdict
        val kind = when {
            a.outcome.correct -> StatusKind.SUCCESS
            verdict == AnswerVerdict.ALMOST -> StatusKind.WARNING
            else -> StatusKind.ERROR
        }
        val title = when {
            verdict == AnswerVerdict.CORRECT_WITH_ACCENT_SLIP -> s[K.FEEDBACK_CORRECT_ACCENT]
            a.outcome.correct -> s[K.FEEDBACK_CORRECT]
            verdict == AnswerVerdict.ALMOST -> s[K.FEEDBACK_ALMOST]
            else -> s[K.FEEDBACK_INCORRECT]
        }
        val detail = buildList {
            if (a.outcome.expected.isNotBlank() && (!a.outcome.correct || verdict == AnswerVerdict.CORRECT_WITH_ACCENT_SLIP)) add(s.f(K.FEEDBACK_ANSWER_WAS, a.outcome.expected))
            if (ex is Exercise.Dictation && !a.outcome.correct) {
                val missing = AnswerChecker.missingWords(a.userAnswer, ex.audioText)
                if (missing.isNotEmpty()) add(s.f(K.FEEDBACK_MISSING_WORDS, missing.joinToString(", ")))
            }
        }.joinToString("\n").ifEmpty { null }
        return Triple(kind, title, detail)
    }

    val c = PolyglotTheme.colors
    val twoPanes = com.polyglot.academy.ui.designsystem.LocalWidthClass.current.twoPanes
    val actions = remember { ExerciseActionSlot() }
    val tilePool = remember(lessonId) { lesson.exercises.filterIsInstance<Exercise.Translate>().mapNotNull { it.acceptedAnswers.firstOrNull() } }
    val keys = remember { com.polyglot.academy.ui.feature.lesson.ExerciseKeySlot() }
    CompositionLocalProvider(LocalExerciseActions provides actions, com.polyglot.academy.ui.feature.lesson.LocalExerciseKeys provides keys) { com.polyglot.academy.ui.designsystem.KeyShortcuts(
        focusKey = Triple(index, answered, summary != null),
        onEnter = {
            when {
                summary != null -> false
                answered && lastAnswer != null -> { advance(); true }
                !answered -> keys.enter()
                else -> false
            }
        },
        onNumber = { n -> !answered && summary == null && keys.number(n) },
    ) { Scaffold(containerColor = c.background, topBar = {
        // The app draws edge to edge: the real status-bar height replaces a fixed 24dp, so the close
        // button clears tall cut-outs and desktop loses the empty band (UX-06).
        Row(Modifier.fillMaxWidth().windowInsetsPadding(androidx.compose.foundation.layout.WindowInsets.statusBars).padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { if (summary != null) app.nav.pop() else confirmExit = true }) { Icon(PolyIcons.Close, s[K.CLOSE]) }
            if (summary == null && index > 0) IconButton(onClick = { goBack() }) { Icon(PolyIcons.ArrowBack, s[K.PLAYER_PREVIOUS]) }
            if (summary == null && index >= 0) {
                val desc = s.f(K.PLAYER_PROGRESS, index + 1, lesson.exercises.size)
                // The bar grows to the next step instead of jumping; at once with reduced motion.
                val shown by androidx.compose.animation.core.animateFloatAsState(
                    (index + 1).toFloat() / lesson.exercises.size,
                    PolyglotTheme.motion.tween(com.polyglot.academy.ui.designsystem.MotionToken.MEDIUM), label = "progress")
                LinearProgressIndicator(
                    progress = { shown },
                    modifier = Modifier.weight(1f).height(10.dp).clip(RoundedCornerShape(5.dp)).semantics { contentDescription = desc },
                    color = c.primary, trackColor = c.progressTrack, drawStopIndicator = {},
                )
                Text("${index + 1}/${lesson.exercises.size}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 12.dp))
                // Back at an earlier exercise, the learner can step forward again without answering it.
                if (revisiting && !answered) IconButton(onClick = { advance() }) { Icon(PolyIcons.ArrowForward, s[K.PLAYER_NEXT]) }
            }
        }
    }, bottomBar = {
        // The buttons stay in reach under the thumb and above the keyboard, however long the exercise is.
        Column(Modifier.fillMaxWidth().imePadding().navigationBarsPadding()) {
            val pinned = actions.content
            val feedbackFor = lastAnswer.takeIf { summary == null && answered && index >= 0 }
            if (feedbackFor != null) {
                val ex = lesson.exercises[index]
                val canRetry = !feedbackFor.outcome.correct && !(voiceAvailable == false && ex.needsAudio)
                val retry = { answered = false; lastAnswer = null; attempt++; shownAt = services.clock.nowMillis() }
                val nextLabel = if (index >= lesson.exercises.lastIndex) s[K.DONE] else s[K.CONTINUE]
                if (twoPanes) ContentColumn(padding = PaddingValues(vertical = 12.dp)) {
                    // A wide window has room for the verdict beside the exercise; only the buttons are pinned.
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (canRetry) SecondaryButton(s[K.RETRY], retry, Modifier.weight(1f))
                        PrimaryButton(nextLabel, { advance() }, Modifier.weight(1f))
                    }
                } else key(index, attempt) {
                    // On a phone the verdict is pinned with its buttons, so it is never below the fold (UX-04).
                    val (kind, title, detail) = verdictOf(feedbackFor, ex)
                    val explanation = ex.explanation?.forLanguage(explain)
                    val why: (@Composable ColumnScope.() -> Unit)? = if (explanation == null) null else { { ExplanationRow(explanation) } }
                    VerdictBar(kind, title, nextLabel, { advance() }, detail = detail,
                        secondary = if (canRetry) s[K.RETRY] else null, onSecondary = retry,
                        whyLabel = s[K.EXPLANATION], why = why,
                        openLabel = s[K.STATE_OPEN], closedLabel = s[K.STATE_CLOSED], cue = true)
                }
            } else if (summary == null && pinned != null) {
                ContentColumn(padding = PaddingValues(vertical = 12.dp)) { pinned() }
            }
        }
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())) {
            ContentColumn(padding = PaddingValues(vertical = 12.dp), wide = summary == null && index >= 0) {
                val sum = summary
                if (sum != null && practisingMistakes) {
                    val ctx = ExerciseContext(lesson.language, explain, speaker, hintsOn, enrollment?.showTransliteration != false, enrollment?.useTraditionalCharacters == true, hiddenReadings, tilePool,
                        immersionLevel = lesson.level.takeIf { app.profile.immersion })
                    MistakeRound(sum.mistakes, ctx, explain) { practisingMistakes = false }
                }
                else if (sum != null) SummaryView(lesson, sum, onRetry = onRetry, onPractiseMistakes = { practisingMistakes = true })
                else if (index >= 0) {
                    val ex = lesson.exercises[index]
                    // On a tablet or desktop the feedback and its explanation sit beside the exercise, so the
                    // learner reads why while the sentence they answered is still in view.
                    TwoPane(first = {
                    adaptMessage?.let { Banner(BannerKind.INFO, s[it]) }
                    if (revisiting) Banner(BannerKind.INFO, s[K.PLAYER_REVISIT_NOTE])
                    val ctx = ExerciseContext(lesson.language, explain, speaker, hintsOn, enrollment?.showTransliteration != false, enrollment?.useTraditionalCharacters == true, hiddenReadings, tilePool,
                        immersionLevel = lesson.level.takeIf { app.profile.immersion })
                    if (voiceAvailable == false && ex.needsAudio) {
                        Banner(BannerKind.WARNING, s.f(K.LISTEN_NO_VOICE, Labels.language(s, lesson.language)))
                        if (!answered) SecondaryButton(s[K.LISTEN_SKIP], { advance() }, Modifier.fillMaxWidth())
                    }
                    // The next exercise slides in reading direction (MOT-10).
                    StepTransition(index, { it }) { i ->
                        val shown = lesson.exercises[i]
                        key(i, attempt) { ExerciseView(shown, ctx, answered && i == index) { onAnswer(shown, it) } }
                    }
                    }, second = {
                    val a = lastAnswer
                    if (!(answered && a != null) && twoPanes) {
                        PolyCard { Text(s[K.PLAYER_FEEDBACK_HERE], style = MaterialTheme.typography.bodyMedium, color = c.textMuted) }
                    }
                    if (answered && a != null) {
                        if (twoPanes) {
                            val (_, title, detail) = verdictOf(a, ex)
                            FeedbackPanel(a.outcome.correct, title, detail) {
                                ex.explanation?.let { ExplanationRow(it.forLanguage(explain)) }
                            }
                        }
                        com.polyglot.academy.ui.feature.common.ReportContentButton(lesson.language, "${lesson.id}/${ex.id}", a.promptText.ifBlank { ex.id })
                    }
                    })
                }
            }
        }
    } } }
}

@Composable
private fun SummaryView(lesson: Lesson, sum: Summary, onRetry: () -> Unit, onPractiseMistakes: () -> Unit) {
    val app = LocalApp.current
    val s = LocalStrings.current
    val c = PolyglotTheme.colors
    val pct = (sum.score * 100).toInt()
    val passed = sum.score >= com.polyglot.academy.core.model.LessonProgress.PASS_THRESHOLD
    // UX-05: the result in a few lines, then one primary action. The details open on demand below it.
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        com.polyglot.academy.ui.designsystem.LessonResult(sum.score.toFloat(), passed, s.f(K.SUMMARY_SCORE_DESC, pct), { s.f(K.SUMMARY_SCORE, it) },
            if (passed) c.success else c.accent)
        Text(s[K.SUMMARY_TITLE], style = MaterialTheme.typography.headlineSmall)
        val stats = listOfNotNull(
            s.f(K.SUMMARY_CORRECT, sum.correct, sum.total).takeIf { sum.total > 0 },
            s.f(K.SUMMARY_TIME, Labels.clockTime(sum.seconds)),
            s.plural(K.SUMMARY_NEW_WORDS, sum.newWords).takeIf { sum.newWords > 0 },
        ).joinToString(" · ")
        Text(stats, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Text(if (passed) s[K.SUMMARY_PASSED] else s[K.SUMMARY_NOT_PASSED], style = MaterialTheme.typography.bodySmall, color = c.textSecondary,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        if (sum.total > 0 && sum.mistakes.isEmpty()) StatusChip(StatusKind.SUCCESS, s[K.SUMMARY_NO_MISTAKES])
        sum.unlocked.forEach { StatusChip(StatusKind.SUCCESS, s.f(K.SUMMARY_UNLOCKED, Labels.achievement(s, it))) }
    }
    val next = sum.next
    if (next != null) {
        val route = if (WordLessons.isWordLesson(next.id)) Route.LessonPlayer(next.id, restart = true) else Route.LessonOverview(next.id)
        PrimaryButton("${s[K.SUMMARY_NEXT]}: ${s.gloss(next.title)}", { app.nav.replace(route) }, Modifier.fillMaxWidth())
    } else PrimaryButton(s[K.SUMMARY_HOME], { app.nav.home() }, Modifier.fillMaxWidth())
    if (sum.mistakes.isNotEmpty()) SecondaryButton(s.plural(K.SUMMARY_PRACTISE_COUNT, sum.mistakes.size), onPractiseMistakes, Modifier.fillMaxWidth())
    MistakeList(sum)
    LessonFeedbackCard(lesson, sum.score)
    QuietButton(s[K.SUMMARY_RETRY], onRetry)
    if (next != null) QuietButton(s[K.SUMMARY_HOME], { app.nav.home() })
}

/** The optional question after a lesson (REC-023): one tap, then an optional note. Stays on the device. */
@Composable
private fun LessonFeedbackCard(lesson: Lesson, score: Double) {
    val app = LocalApp.current
    val s = LocalStrings.current
    val c = PolyglotTheme.colors
    val scope = rememberCoroutineScope()
    var chosen by rememberSaveable(lesson.id) { mutableStateOf<com.polyglot.academy.core.model.LessonDifficulty?>(null) }
    var note by rememberSaveable(lesson.id) { mutableStateOf("") }
    var noteSaved by rememberSaveable(lesson.id) { mutableStateOf(false) }
    PolyCard {
        Text(s[K.FEEDBACK_ASK], style = MaterialTheme.typography.titleSmall)
        ChipGroup(com.polyglot.academy.core.model.LessonDifficulty.entries, setOfNotNull(chosen), {
            when (it) {
                com.polyglot.academy.core.model.LessonDifficulty.EASY -> s[K.FEEDBACK_EASY]
                com.polyglot.academy.core.model.LessonDifficulty.RIGHT -> s[K.FEEDBACK_RIGHT]
                com.polyglot.academy.core.model.LessonDifficulty.HARD -> s[K.FEEDBACK_HARD]
            }
        }, { d -> chosen = d; scope.launch { app.services.lessonFeedback.rate(lesson.id, lesson.language, d, score) } })
        if (chosen == null) Text(s[K.FEEDBACK_PRIVATE], style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
        else if (noteSaved) Text(s[K.FEEDBACK_THANKS], style = MaterialTheme.typography.bodySmall, color = c.success)
        else {
            androidx.compose.material3.OutlinedTextField(note, { note = it.take(com.polyglot.academy.core.service.LessonFeedbackService.MAX_NOTE) },
                Modifier.fillMaxWidth(), label = { Text(s[K.FEEDBACK_NOTE]) }, maxLines = 3)
            QuietButton(s[K.FEEDBACK_SAVE_NOTE], { scope.launch { app.services.lessonFeedback.note(lesson.id, note); noteSaved = true } }, enabled = note.isNotBlank())
        }
    }
}

/** What went wrong on the first try, each with the learner's answer and the right one, folded until asked for. */
@Composable
private fun MistakeList(sum: Summary) {
    val s = LocalStrings.current
    val c = PolyglotTheme.colors
    if (sum.total == 0 || sum.mistakes.isEmpty()) return
    ExpandableSection(s.f(K.SUMMARY_MISTAKES, sum.mistakes.size), s[K.STATE_OPEN], s[K.STATE_CLOSED]) {
    val big = MaterialTheme.typography.bodyLarge.copy(textDirection = androidx.compose.ui.text.style.TextDirection.Content)
    val small = MaterialTheme.typography.bodyMedium.copy(textDirection = androidx.compose.ui.text.style.TextDirection.Content)
    sum.mistakes.forEach { (ex, a) ->
        PolyCard {
            Text(a.promptText.ifBlank { s.gloss(ex.instruction) }, Modifier.fillMaxWidth(), style = big)
            val expected = a.outcome.expected
            if (a.userAnswer.isNotBlank() && a.userAnswer != expected) Text(s.f(K.SUMMARY_YOUR_ANSWER, a.userAnswer), Modifier.fillMaxWidth(), style = small, color = c.error)
            if (expected.isNotBlank()) Text(s.f(K.FEEDBACK_ANSWER_WAS, expected), Modifier.fillMaxWidth(), style = small, color = c.success)
        }
    }
    }
}

/**
 * The exercises missed on the first try, once more, right after the lesson. Practice only: the lesson score
 * and the review schedule were set by the first answers and are not changed here.
 */
@Composable
private fun MistakeRound(items: List<Pair<Exercise, Answer>>, ctx: ExerciseContext, explain: LanguageCode, onDone: () -> Unit) {
    val s = LocalStrings.current
    val c = PolyglotTheme.colors
    var i by remember { mutableIntStateOf(0) }
    var attempt by remember { mutableIntStateOf(0) }
    var last by remember { mutableStateOf<Answer?>(null) }
    var right by remember { mutableIntStateOf(0) }
    val scored = remember { mutableSetOf<Int>() }
    val keys = remember { ExerciseKeySlot() }
    fun next() { i++; last = null; attempt = 0 }
    com.polyglot.academy.ui.designsystem.KeyShortcuts(Triple(i, attempt, last != null), onEnter = {
        when {
            i >= items.size -> { onDone(); true }
            last != null -> { next(); true }
            else -> keys.enter()
        }
    }, onNumber = { n -> i < items.size && last == null && keys.number(n) }) {
        // The buttons of each exercise sit under it here, not in the player's bottom bar.
        CompositionLocalProvider(LocalExerciseActions provides null, LocalExerciseKeys provides keys) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(s[K.LMISTAKE_TITLE], style = MaterialTheme.typography.headlineSmall)
                Text(s[K.LMISTAKE_NOTE], style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                if (i >= items.size) {
                    FeedbackPanel(right * 2 >= items.size, s.f(K.LMISTAKE_DONE, right, items.size), null, cue = false)
                    PrimaryButton(s[K.LMISTAKE_BACK], onDone, Modifier.fillMaxWidth())
                    return@Column
                }
                Text("${i + 1}/${items.size}", style = MaterialTheme.typography.labelLarge)
                val ex = items[i].first
                key(i, attempt) {
                    ExerciseView(ex, ctx, last != null) { a ->
                        if (last != null) return@ExerciseView
                        if (!a.outcome.counted) { next(); return@ExerciseView }
                        last = a
                        if (scored.add(i) && a.outcome.correct) right++
                    }
                }
                last?.let { a ->
                    val detail = if (!a.outcome.correct && a.outcome.expected.isNotBlank()) s.f(K.FEEDBACK_ANSWER_WAS, a.outcome.expected) else null
                    FeedbackPanel(a.outcome.correct, s[if (a.outcome.correct) K.FEEDBACK_CORRECT else K.FEEDBACK_INCORRECT], detail) {
                        ex.explanation?.let { ExplanationRow(it.forLanguage(explain)) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (!a.outcome.correct) SecondaryButton(s[K.RETRY], { last = null; attempt++ }, Modifier.weight(1f))
                        PrimaryButton(if (i >= items.lastIndex) s[K.DONE] else s[K.CONTINUE], { next() }, Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
