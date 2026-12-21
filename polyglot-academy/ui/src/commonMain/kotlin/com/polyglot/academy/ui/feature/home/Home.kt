package com.polyglot.academy.ui.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.polyglot.academy.core.ai.NetworkState
import com.polyglot.academy.core.learning.Recommendation
import com.polyglot.academy.core.learning.RecommendationKind
import com.polyglot.academy.core.learning.RecommendationReason
import com.polyglot.academy.core.model.Languages
import com.polyglot.academy.core.model.Skill
import com.polyglot.academy.core.planner.DailyPlan
import com.polyglot.academy.core.service.DashboardSnapshot
import com.polyglot.academy.core.tutor.TutorRoster
import com.polyglot.academy.ui.app.AppScope
import com.polyglot.academy.ui.app.LoadContent
import com.polyglot.academy.ui.app.LocalApp
import com.polyglot.academy.ui.app.ScrollScreen
import com.polyglot.academy.ui.app.rememberLoader
import com.polyglot.academy.ui.designsystem.TwoPane
import com.polyglot.academy.ui.designsystem.Banner
import com.polyglot.academy.ui.designsystem.BannerKind
import com.polyglot.academy.ui.designsystem.BarChart
import com.polyglot.academy.ui.designsystem.ChartPoint
import com.polyglot.academy.ui.designsystem.HeroIllustration
import com.polyglot.academy.ui.designsystem.HeroKind
import com.polyglot.academy.ui.designsystem.IconBadge
import com.polyglot.academy.ui.designsystem.LabeledProgress
import com.polyglot.academy.ui.designsystem.LevelBadge
import com.polyglot.academy.ui.designsystem.PolyCard
import com.polyglot.academy.ui.designsystem.QuietButton
import com.polyglot.academy.ui.designsystem.SecondaryButton
import com.polyglot.academy.ui.designsystem.PolyglotTheme
import com.polyglot.academy.ui.designsystem.PrimaryButton
import com.polyglot.academy.ui.designsystem.ProgressRing
import com.polyglot.academy.ui.designsystem.SectionHeader
import com.polyglot.academy.ui.i18n.K
import com.polyglot.academy.ui.i18n.Labels
import com.polyglot.academy.ui.i18n.LocalStrings
import com.polyglot.academy.ui.i18n.Localizer
import com.polyglot.academy.ui.navigation.Route
import com.polyglot.academy.ui.navigation.Tab
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.semantics.Role
import com.polyglot.academy.ui.designsystem.ContentColumn
import com.polyglot.academy.ui.designsystem.minTouchTarget
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

data class HomeData(val snapshot: DashboardSnapshot, val plan: DailyPlan, val loop: com.polyglot.academy.core.gamification.DailyLoop,
    val weak: com.polyglot.academy.core.learning.WeakTopic? = null)

@Composable
fun HomeScreen() {
    val app = LocalApp.current
    val s = LocalStrings.current
    val loader = rememberLoader(app.profile.activeLearningLanguage, app.profile.dailyMinutes, app.profile.dailyXpGoal, app.profile.learningLanguages) {
        HomeData(app.services.dashboard.snapshot(), app.services.plans.today(), app.services.gamification.today(app.profile.activeLearningLanguage),
            app.services.weakness.suggestion(app.profile.activeLearningLanguage))
    }
    val name = app.profile.displayName.trim().takeIf { it.isNotEmpty() }?.let { if (s.isRtl) "، $it" else ", $it" } ?: ""
    val greeting = s.f(greetingKey(app.services.clock.nowMillis()), name)
    var offline by remember { mutableStateOf(false) }
    // Polled on a background dispatcher: an endless loop on the composition's clock keeps the screen
    // from ever being idle, which made UI tests on the home screen hang.
    LaunchedEffect(Unit) {
        withContext(kotlinx.coroutines.Dispatchers.Default) { while (true) { offline = app.services.platform.network() == NetworkState.OFFLINE; delay(15_000) } }
    }
    ScrollScreen(title = greeting, showBack = false, tab = Tab.HOME, wide = true, actions = {
        if (!app.services.edition.singleLanguage) LanguageSwitcher()
        IconButton(onClick = { app.nav.push(Route.Search) }) { Icon(Icons.Filled.Search, s[K.SEARCH]) }
    }) {
        if (offline) Banner(BannerKind.WARNING, s[K.OFFLINE_BANNER])
        LoadContent(loader) { data -> HomeContent(data) }
    }
}

@Composable
private fun LanguageSwitcher() {
    val app = LocalApp.current
    val s = LocalStrings.current
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf(false) }
    IconButton(onClick = { open = true }) { Icon(Icons.Filled.Translate, s[K.HOME_SWITCH_LANGUAGE]) }
    DropdownMenu(open, onDismissRequest = { open = false }) {
        Languages.all.filter { it.code != app.profile.nativeLanguage && app.services.edition.canLearn(it.code) }.forEach { lp ->
            DropdownMenuItem(
                text = { Text(lp.displayName(s.language) + if (lp.code == app.profile.activeLearningLanguage) " ✓" else "") },
                onClick = { open = false; scope.launch { app.services.store.updateProfile { it.copy(activeLearningLanguage = lp.code) } } },
            )
        }
    }
}

private fun greetingKey(nowMillis: Long): K {
    @OptIn(kotlin.time.ExperimentalTime::class)
    val hour = kotlin.time.Instant.fromEpochMilliseconds(nowMillis).toLocalDateTime(TimeZone.currentSystemDefault()).hour
    return when (hour) { in 5..11 -> K.HOME_GREETING_MORNING; in 12..17 -> K.HOME_GREETING_AFTERNOON; else -> K.HOME_GREETING_EVENING }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun androidx.compose.foundation.layout.ColumnScope.HomeContent(data: HomeData) {
    val app = LocalApp.current
    val s = LocalStrings.current
    val c = PolyglotTheme.colors
    val snap = data.snapshot

    FlowRow(verticalArrangement = Arrangement.spacedBy(6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(s.f(K.HOME_LEARNING, Labels.language(s, snap.language)), style = MaterialTheme.typography.bodyLarge, color = c.textSecondary)
        snap.level?.let { LevelBadge(it, Labels.levelName(s, it) + if (snap.levelIsEstimate) " · " + s[K.HOME_LEVEL_ESTIMATE] else "") }
    }

    if (snap.isNewLearner) {
        PolyCard(containerColor = c.primaryContainer.copy(alpha = if (c.isDark) 0.4f else 0.55f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(s[if (snap.level != null && snap.nextLesson != null) K.HOME_NEW_TITLE_READY else K.HOME_NEW_TITLE], style = MaterialTheme.typography.titleMedium)
                    Text(s[K.HOME_NEW_BODY], style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                }
                HeroIllustration(HeroKind.WELCOME, s[K.ILLUSTRATION], size = 88.dp)
            }
        }
    }

    // A new learner sees one thing to do. Goals, counters and shortcuts would all read zero.
    if (snap.isNewLearner) { RecommendationCard(snap.recommendation, snap); return }

    // On a tablet or desktop: what to do today on one side, how the week went on the other.
    // Each activity has one way in from here (UX-02): the rest lives in its own tab.
    TwoPane(first = {
        RecommendationCard(snap.recommendation, snap)
        TodayCard(data)
        data.weak?.let { WeakSpotCard(it, snap.language) }
    }, second = {
        SectionHeader(s[K.HOME_THIS_WEEK], action = s[K.SEE_ALL], onAction = { app.nav.push(Route.Progress) })
        PolyCard {
            val points = snap.summary.observedMinutesByDay.map { ChartPoint(Labels.dayInitial(s, it.date.dayOfWeek.ordinal + 1), it.value) }
            BarChart(points, s.f(K.HOME_WEEK_CHART_DESC, snap.summary.observedMinutesByDay.joinToString { "${Labels.day(s, it.date.dayOfWeek.ordinal + 1)} ${it.value.toInt()}" }), height = 96.dp)
        }
    })
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecommendationCard(rec: Recommendation, snap: DashboardSnapshot) {
    val app = LocalApp.current
    val s = LocalStrings.current
    val c = PolyglotTheme.colors
    val title = recommendationTitle(s, rec, snap)
    val reason = if (rec.reason == RecommendationReason.MANY_REVIEWS_DUE) s.plural(K.REASON_MANY_REVIEWS_DUE, snap.dueReviews) else Labels.reason(s, rec.reason)
    PolyCard(containerColor = c.primaryContainer.copy(alpha = if (c.isDark) 0.4f else 0.55f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Filled.Bolt, c.onPrimary, c.primary, size = 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(s[K.HOME_RECOMMENDED], style = MaterialTheme.typography.labelMedium, color = c.primary)
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
        }
        Text(reason, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
        if (rec.kind != RecommendationKind.ALL_DONE) {
            val start = s[if (rec.kind == RecommendationKind.CONTINUE_LESSON) K.HOME_CONTINUE else K.HOME_START]
            PrimaryButton(if (rec.estimatedMinutes > 0) "$start · ${s.plural(K.MINUTES, rec.estimatedMinutes)}" else start,
                { openRecommendation(app, rec, snap) }, Modifier.fillMaxWidth())
        }
        // The suggestion is only a suggestion: two alternatives sit under it, the rest are in the tabs.
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            otherActivities(s, rec, snap).take(2).forEach { (label, open) -> QuietButton(label, { open(app) }) }
        }
    }
}

/** Other things to do now, besides the suggestion, most useful first: only those that apply (reviews due, mistakes to fix…). */
private fun otherActivities(s: Localizer, rec: Recommendation, snap: DashboardSnapshot): List<Pair<String, (AppScope) -> Unit>> = buildList {
    if (snap.dueReviews > 0 && rec.kind != RecommendationKind.REVIEW_DUE) add(s.plural(K.HOME_OTHER_REVIEW, snap.dueReviews) to { a: AppScope -> a.nav.push(Route.Review) })
    if (snap.unresolvedMistakes > 0 && rec.kind != RecommendationKind.MISTAKE_REVIEW) add(s[K.REC_MISTAKE_REVIEW] to { a: AppScope -> a.nav.push(Route.Mistakes) })
    val lesson = snap.interruptedLesson ?: snap.nextLesson
    if (lesson != null && rec.kind != RecommendationKind.CONTINUE_LESSON && rec.kind != RecommendationKind.NEXT_LESSON) {
        add(s.f(K.REC_NEXT_LESSON, s.gloss(lesson.title)) to { a: AppScope -> a.nav.push(Route.LessonOverview(lesson.id)) })
    }
    if (rec.kind != RecommendationKind.CONVERSATION) {
        add(s[K.REC_CONVERSATION] to { a: AppScope -> openRecommendation(a, rec.copy(kind = RecommendationKind.CONVERSATION), snap) })
    }
}

internal fun recommendationTitle(s: Localizer, rec: Recommendation, snap: DashboardSnapshot): String = when (rec.kind) {
    RecommendationKind.REVIEW_DUE -> s[K.REC_REVIEW_DUE]
    RecommendationKind.MISTAKE_REVIEW -> s[K.REC_MISTAKE_REVIEW]
    RecommendationKind.CONTINUE_LESSON -> s.f(K.REC_CONTINUE_LESSON, snap.interruptedLesson?.let { s.gloss(it.title) } ?: "")
    RecommendationKind.NEXT_LESSON -> s.f(K.REC_NEXT_LESSON, snap.nextLesson?.let { s.gloss(it.title) } ?: "")
    RecommendationKind.SKILL_PRACTICE -> s.f(K.REC_SKILL_PRACTICE, Labels.skill(s, rec.skill ?: Skill.VOCABULARY))
    RecommendationKind.CONVERSATION -> s[K.REC_CONVERSATION]
    RecommendationKind.ASSESSMENT -> s[K.REC_ASSESSMENT]
    RecommendationKind.RELAXATION -> s[K.REC_RELAXATION]
    RecommendationKind.ALL_DONE -> s[K.REC_ALL_DONE]
}

internal fun openRecommendation(app: AppScope, rec: Recommendation, snap: DashboardSnapshot) {
    val nav = app.nav
    when (rec.kind) {
        RecommendationKind.REVIEW_DUE -> nav.push(Route.Review)
        RecommendationKind.MISTAKE_REVIEW -> nav.push(Route.Mistakes)
        // One tap from the home screen to the first exercise (ADVISORY_BOARD REC-019); the overview stays one tap away in the course.
        RecommendationKind.CONTINUE_LESSON, RecommendationKind.NEXT_LESSON -> rec.referenceId?.let { nav.push(Route.LessonPlayer(it)) }
        RecommendationKind.SKILL_PRACTICE -> nav.push(skillRoute(rec.skill))
        RecommendationKind.CONVERSATION -> {
            val tutor = TutorRoster.byId(snap.profile.preferredTutorId)?.takeIf { it.teaches(snap.language) } ?: TutorRoster.defaultFor(snap.language, snap.level ?: com.polyglot.academy.core.model.CefrLevel.A1)
            nav.push(Route.Conversation(tutor.id))
        }
        RecommendationKind.ASSESSMENT -> nav.push(Route.Assessment(snap.language))
        RecommendationKind.RELAXATION -> nav.push(Route.Relax)
        RecommendationKind.ALL_DONE -> {}
    }
}

internal fun skillRoute(skill: Skill?): Route = when (skill) {
    Skill.READING, Skill.COMPREHENSION -> Route.Reading
    Skill.LISTENING -> Route.Listening
    Skill.WRITING -> Route.Writing
    Skill.PRONUNCIATION -> Route.Pronunciation
    Skill.GRAMMAR -> Route.Grammar
    Skill.SPEAKING, Skill.FLUENCY, Skill.FUNCTIONAL -> Route.Scenarios
    else -> Route.Review
}

/** Today in one card: the daily goal the learner chose, reviews and streak, and the quests, which open in a sheet. */
@Composable
private fun TodayCard(data: HomeData) {
    val s = LocalStrings.current
    val c = PolyglotTheme.colors
    val snap = data.snapshot
    val loop = data.loop
    var questsOpen by remember { mutableStateOf(false) }
    PolyCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val fraction = snap.minutesToday.toFloat() / snap.dailyGoalMinutes.coerceAtLeast(1)
            ProgressRing(fraction, description = s.f(K.HOME_GOAL_RING_DESC, snap.minutesToday, snap.dailyGoalMinutes), size = 64.dp) {
                Text(s.f(K.PERCENT, (fraction.coerceAtMost(1f) * 100).toInt()), style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(s[K.HOME_DAILY_GOAL], style = MaterialTheme.typography.titleMedium)
                Text(s.f(K.HOME_GOAL_PROGRESS, snap.minutesToday, snap.dailyGoalMinutes), style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            TodayLine(Icons.Filled.Replay, c.secondary, if (snap.dueReviews > 0) s.plural(K.HOME_REVIEWS_DUE, snap.dueReviews) else s[K.HOME_NO_REVIEWS])
            if (snap.profile.showPointsAndStreak) TodayLine(Icons.Filled.LocalFireDepartment, c.accent,
                if (loop.streakDays > 0) s.plural(K.HOME_STREAK, loop.streakDays) else s[K.HOME_STREAK_START])
        }
        if (snap.profile.showPointsAndStreak && loop.quests.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().clickable(role = Role.Button) { questsOpen = true }.minTouchTarget(),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(s[K.GAME_QUESTS], Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                Text("${loop.quests.count { it.done }}/${loop.quests.size}", style = MaterialTheme.typography.labelLarge)
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = c.iconTint)
            }
        }
    }
    if (questsOpen) QuestsSheet(loop) { questsOpen = false }
}

/** The day's quests, the points rank and what they are for: details that would crowd the home screen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuestsSheet(loop: com.polyglot.academy.core.gamification.DailyLoop, onClose: () -> Unit) {
    val s = LocalStrings.current
    val c = PolyglotTheme.colors
    ModalBottomSheet(onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = c.surface) {
        ContentColumn(Modifier.verticalScroll(rememberScrollState()), padding = PaddingValues(bottom = 24.dp)) {
            SectionHeader(s[K.GAME_QUESTS], action = s[K.CLOSE], onAction = onClose)
            loop.quests.forEach { q ->
                LabeledProgress((if (q.done) "✓ " else "") + s.f(K.valueOf("QUEST_${q.kind.name}"), q.target), "${q.progress.coerceAtMost(q.target)}/${q.target}", q.fraction,
                    color = if (q.done) c.success else c.primary)
            }
            Text(s.f(K.GAME_LEVEL, loop.level, loop.xpIntoLevel, loop.xpForLevel), style = MaterialTheme.typography.bodyMedium)
            if (loop.freezes > 0) Text(s.plural(K.GAME_FREEZES, loop.freezes), style = MaterialTheme.typography.bodyMedium)
            if (loop.freezeUsedRecently) Text(s[K.GAME_FREEZE_USED], style = MaterialTheme.typography.bodyMedium)
            Text(s.f(K.GAME_QUEST_BONUS, com.polyglot.academy.core.gamification.XpRules.QUEST_BONUS), style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
        }
    }
}

@Composable
private fun TodayLine(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: androidx.compose.ui.graphics.Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = PolyglotTheme.colors.textPrimary)
    }
}

/** The topic the learner keeps getting wrong, with one button to a short session on it (ADVISORY_BOARD REC-011). */
@Composable
private fun WeakSpotCard(topic: com.polyglot.academy.core.learning.WeakTopic, language: com.polyglot.academy.core.model.LanguageCode) {
    val app = LocalApp.current
    val s = LocalStrings.current
    val c = PolyglotTheme.colors
    val explain = if (app.profile.explanationLanguage == com.polyglot.academy.core.model.LanguageCode.ARABIC && language != com.polyglot.academy.core.model.LanguageCode.ARABIC)
        com.polyglot.academy.core.model.LanguageCode.ARABIC else com.polyglot.academy.core.model.LanguageCode.ENGLISH
    PolyCard {
        Text(s.f(K.WEAK_CARD_TITLE, topic.title.forLanguage(explain)), style = MaterialTheme.typography.titleMedium)
        Text(s.f(K.WEAK_CARD_BODY, topic.mistakes, com.polyglot.academy.core.learning.Weakness.SESSION), style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
        com.polyglot.academy.ui.designsystem.SecondaryButton(s[K.WEAK_CARD_START], { app.nav.push(Route.WeakSpot(topic.key)) }, Modifier.fillMaxWidth())
    }
}
