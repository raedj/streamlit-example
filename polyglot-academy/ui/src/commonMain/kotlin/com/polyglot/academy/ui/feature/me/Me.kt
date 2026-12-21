package com.polyglot.academy.ui.feature.me

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.polyglot.academy.core.model.CefrLevel
import com.polyglot.academy.core.model.LanguageCode
import com.polyglot.academy.core.model.LanguageEnrollment
import com.polyglot.academy.core.model.Languages
import com.polyglot.academy.core.util.toLocalDate
import com.polyglot.academy.ui.app.LocalApp
import com.polyglot.academy.ui.app.ScrollScreen
import com.polyglot.academy.ui.designsystem.AppTextField
import com.polyglot.academy.ui.designsystem.LevelBadge
import com.polyglot.academy.ui.designsystem.PolyCard
import com.polyglot.academy.ui.designsystem.PolyglotTheme
import com.polyglot.academy.ui.designsystem.QuietButton
import com.polyglot.academy.ui.designsystem.SectionHeader
import com.polyglot.academy.ui.designsystem.StateMessage
import com.polyglot.academy.ui.i18n.K
import com.polyglot.academy.ui.i18n.Labels
import com.polyglot.academy.ui.i18n.LocalStrings
import com.polyglot.academy.ui.navigation.Route
import com.polyglot.academy.ui.navigation.SettingsSection
import com.polyglot.academy.ui.navigation.Tab
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.polyglot.academy.ui.app.Load
import com.polyglot.academy.ui.app.rememberLoader
import com.polyglot.academy.ui.designsystem.ConfirmDialog
import com.polyglot.academy.ui.designsystem.ContentColumn
import com.polyglot.academy.ui.designsystem.ListRow
import com.polyglot.academy.ui.designsystem.StatTile
import com.polyglot.academy.ui.designsystem.StatusChip
import com.polyglot.academy.ui.designsystem.StatusKind

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun MeScreen() {
    val app = LocalApp.current
    val s = LocalStrings.current
    val c = PolyglotTheme.colors
    val scope = rememberCoroutineScope()
    val profile = app.profile
    val active = profile.activeLearningLanguage
    var editingName by remember { mutableStateOf(false) }
    var choosingLanguage by remember { mutableStateOf(false) }
    ScrollScreen(s[K.ME_TITLE], showBack = false, tab = Tab.ME, actions = {
        IconButton(onClick = { app.nav.push(Route.Settings) }) { Icon(Icons.Filled.Settings, s[K.ME_SETTINGS]) }
    }) {
        val name = profile.displayName.ifBlank { s[K.PROFILE_ANONYMOUS] }
        PolyCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(48.dp).clip(CircleShape).background(c.primary), contentAlignment = Alignment.Center) {
                    Text(name.take(1).uppercase(), style = MaterialTheme.typography.titleLarge, color = c.onPrimary, modifier = Modifier.clearAndSetSemantics {})
                }
                Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                IconButton(onClick = { editingName = true }) { Icon(Icons.Filled.Edit, s[K.PROFILE_EDIT_NAME], tint = c.iconTint) }
            }
            // With larger text the button goes under the level instead of squeezing it.
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(4.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(s.f(K.HOME_LEARNING, Labels.language(s, active)), style = MaterialTheme.typography.bodyLarge)
                    profile.enrollment(active)?.let { LevelBadge(it.startingLevel, Labels.levelName(s, it.startingLevel) + if (it.levelFromAssessment) " · " + s[K.HOME_LEVEL_ESTIMATE] else "") }
                }
                if (!app.services.edition.singleLanguage) QuietButton(s[K.HOME_SWITCH_LANGUAGE], { choosingLanguage = true })
            }
        }

        SectionHeader(s[K.PROGRESS_TITLE], action = s[K.SEE_ALL], onAction = { app.nav.push(Route.Progress) })
        val loader = rememberLoader(active) { app.services.dashboard.snapshot() }
        val snap = (loader.state as? Load.Ready)?.value
        if (snap != null && snap.isNewLearner) Text(s[K.PROGRESS_EMPTY_BODY], style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
        else Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // The tiles keep their place while the numbers load, so nothing below them jumps.
            val sum = snap?.summary
            StatTile(sum?.observedLessonsCompleted?.toString() ?: "–", s[K.TOTAL_LESSONS], Icons.Filled.AutoStories, c.primary, Modifier.weight(1f).fillMaxHeight())
            StatTile(sum?.observedWordsReviewed?.toString() ?: "–", s[K.TOTAL_REVIEWS], Icons.Filled.Replay, c.secondary, Modifier.weight(1f).fillMaxHeight())
            StatTile(sum?.let { s.plural(K.DAYS, it.longestStreakDays) } ?: "–", s[K.TOTAL_STREAK], Icons.Filled.LocalFireDepartment, c.accent, Modifier.weight(1f).fillMaxHeight())
        }

        SectionHeader(s[K.ME_TOOLS])
        PolyCard(contentPadding = 12.dp) {
            ListRow(s[K.ME_VOCAB], Icons.Filled.AutoStories, { app.nav.push(Route.Vocabulary) })
            ListRow(s[K.ME_LIBRARY], Icons.Filled.FolderOpen, { app.nav.push(Route.Library) })
            ListRow(s[K.ME_PLAN], Icons.Filled.CalendarMonth, { app.nav.push(Route.Plan) })
            ListRow(s[K.ME_HISTORY], Icons.Filled.History, { app.nav.push(Route.History) })
            ListRow(s[K.ME_ASSESS], Icons.Filled.Assessment, { app.nav.push(Route.Assessment(active)) })
        }
        SectionHeader(s[K.ME_SUPPORT])
        PolyCard(contentPadding = 12.dp) {
            ListRow(s[K.ME_HELP], Icons.AutoMirrored.Filled.Help, { app.nav.push(Route.SettingsPage(SettingsSection.HELP)) })
        }
    }
    if (editingName) NameDialog(profile.displayName, { editingName = false }) { new ->
        editingName = false
        scope.launch { app.services.store.updateProfile { it.copy(displayName = new) } }
    }
    if (choosingLanguage) LanguageSheet(scope) { choosingLanguage = false }
}

@Composable
private fun NameDialog(current: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    val s = LocalStrings.current
    var name by remember { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = PolyglotTheme.colors.surface,
        title = { Text(s[K.PROFILE_EDIT_NAME]) },
        text = { AppTextField(name, { name = it.take(40) }, s[K.PROFILE_NAME], onSubmit = { onSave(name.trim()) }) },
        confirmButton = { QuietButton(s[K.SAVE], { onSave(name.trim()) }) },
        dismissButton = { QuietButton(s[K.CANCEL], onDismiss) },
    )
}

/** Switching to a language already being learned is one tap; adding one changes the profile, so it is confirmed first (UX-10). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LanguageSheet(scope: kotlinx.coroutines.CoroutineScope, onClose: () -> Unit) {
    val app = LocalApp.current
    val s = LocalStrings.current
    val profile = app.profile
    var adding by remember { mutableStateOf<LanguageCode?>(null) }
    val enrolled = profile.learningLanguages.map { it.language }.toSet() + profile.activeLearningLanguage
    val available = Languages.all.map { it.code }.filter { it !in enrolled && it != profile.nativeLanguage && app.services.edition.canLearn(it) }
    ModalBottomSheet(onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = PolyglotTheme.colors.surface) {
        ContentColumn(Modifier.verticalScroll(rememberScrollState()), padding = PaddingValues(bottom = 24.dp)) {
            SectionHeader(s[K.PROFILE_LANGUAGES], action = s[K.CLOSE], onAction = onClose)
            enrolled.forEach { code ->
                if (code == profile.activeLearningLanguage) Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(Labels.language(s, code), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    StatusChip(StatusKind.SUCCESS, s[K.PROFILE_ACTIVE])
                } else ListRow(s.f(K.PROFILE_MAKE_ACTIVE, Labels.language(s, code)), Icons.Filled.Translate, {
                    onClose(); scope.launch { app.services.store.updateProfile { it.copy(activeLearningLanguage = code) } }
                })
            }
            if (available.isNotEmpty()) {
                SectionHeader(s[K.PROFILE_ADD_LANGUAGE])
                available.forEach { code -> ListRow(Labels.language(s, code), Icons.Filled.Add, { adding = code }) }
            }
        }
    }
    adding?.let { code ->
        ConfirmDialog(s.f(K.PROFILE_ADD_CONFIRM, Labels.language(s, code)), s[K.PROFILE_ADD_CONFIRM_BODY], s[K.PROFILE_ADD_LANGUAGE], s[K.CANCEL], onConfirm = {
            adding = null; onClose()
            scope.launch {
                app.services.store.updateProfile { p ->
                    p.copy(activeLearningLanguage = code, learningLanguages = p.learningLanguages + LanguageEnrollment(code, Languages.of(code).defaultVariantId, CefrLevel.A1, false))
                }
            }
        }, onDismiss = { adding = null })
    }
}

@Composable
fun HistoryScreen() {
    val app = LocalApp.current
    val s = LocalStrings.current
    val c = PolyglotTheme.colors
    val lang = app.profile.activeLearningLanguage
    val sessions by remember(lang) { app.services.store.sessions(lang) }.collectAsState(emptyList())
    ScrollScreen(s[K.ME_HISTORY]) {
        val done = sessions.filter { it.completed }.sortedByDescending { it.startedAtMillis }
        if (done.isEmpty()) StateMessage(s[K.ME_HISTORY], s[K.HISTORY_EMPTY], illustration = { com.polyglot.academy.ui.designsystem.HeroIllustration(com.polyglot.academy.ui.designsystem.HeroKind.ANALYTICS_EMPTY, s[K.ILLUSTRATION], size = 120.dp) },
            action = s[K.EMPTY_GO_TO_LESSONS], onAction = { app.nav.switchTab(com.polyglot.academy.ui.navigation.Tab.LEARN) })
        done.groupBy { it.startedAtMillis.toLocalDate() }.forEach { (date, list) ->
            SectionHeader(date.toString())
            list.forEach { sess ->
                PolyCard {
                    Text(Labels.session(s, sess.kind), style = MaterialTheme.typography.titleSmall)
                    Text(s.f(K.SESSION_ITEMS, sess.itemsCorrect, sess.itemsCompleted, Labels.clockTime(sess.activeSeconds)), style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                }
            }
        }
    }
}

internal fun explainFor(lang: LanguageCode, preferred: LanguageCode) =
    preferred.takeIf { it != lang } ?: if (lang == LanguageCode.ENGLISH) LanguageCode.ARABIC else LanguageCode.ENGLISH
