package com.polyglot.academy.ui.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.TextButton
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextDirection

/*
 * The shared patterns 11-DESIGN-SYSTEM section 4 asks for (UX-23). Screens adopt them in Phase 6
 * (UX-04 verdict bar, UX-05/UX-12 pinned actions, UX-21/UX-22 states); each is built only from the
 * colour and motion tokens.
 */

/**
 * The answer verdict, pinned to the bottom edge with the button that moves on (UX-04), so it is in view
 * on a small phone however long the exercise is. The state is given by icon and words as well as colour,
 * and is announced at once. [why] is the explanation, opened on demand inside the bar; with [cue] the
 * bar also vibrates and plays the right/wrong sound once, as Settings allow.
 */
@Composable
fun VerdictBar(
    kind: StatusKind,
    title: String,
    nextLabel: String,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    detail: String? = null,
    secondary: String? = null,
    onSecondary: (() -> Unit)? = null,
    whyLabel: String? = null,
    why: (@Composable ColumnScope.() -> Unit)? = null,
    openLabel: String = "",
    closedLabel: String = "",
    cue: Boolean = false,
) {
    val c = PolyglotTheme.colors
    val motion = PolyglotTheme.motion
    val (container, edge) = when (kind) {
        StatusKind.SUCCESS -> c.successContainer to c.success
        StatusKind.WARNING -> c.warningContainer to c.warning
        StatusKind.ERROR -> c.errorContainer to c.error
        StatusKind.INFO -> c.infoContainer to c.info
    }
    if (cue) AnswerCueEffect(kind == StatusKind.SUCCESS)
    var open by remember { mutableStateOf(false) }
    val visible = remember { MutableTransitionState(motion.reduced).apply { targetState = true } }
    AnimatedVisibility(visible, enter = fadeIn(motion.tween(MotionToken.SHORT)) + slideInVertically(motion.tween(MotionToken.MEDIUM)) { it / 2 }) {
        Column(
            modifier.fillMaxWidth().background(container).border(1.dp, edge).navigationBarsPadding()
                .wrapContentWidth().widthIn(max = PolyglotTheme.spacing.maxContentWidth)
                .padding(horizontal = PolyglotTheme.spacing.gutter, vertical = PolyglotTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(PolyglotTheme.spacing.sm),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Assertive }, verticalAlignment = Alignment.CenterVertically) {
                    StatusIcon(kind, null, size = 24.dp)
                    Spacer(Modifier.width(PolyglotTheme.spacing.sm))
                    Column(Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                        if (detail != null) Text(detail, style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content), color = c.textPrimary)
                    }
                }
                if (why != null && whyLabel != null) {
                    TextButton(onClick = { open = !open }, modifier = Modifier.semantics { if (openLabel.isNotEmpty()) stateDescription = if (open) openLabel else closedLabel }) {
                        Text(whyLabel, color = c.textPrimary)
                        Icon(if (open) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, null, tint = c.iconTint)
                    }
                }
            }
            if (open && why != null) {
                // The explanation may be long: it scrolls inside the bar, so the buttons stay in reach.
                Column(Modifier.fillMaxWidth().heightIn(max = 220.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(PolyglotTheme.spacing.xs), content = why)
            }
            ActionPair(nextLabel, onNext, secondary, onSecondary, primaryWeight = 2f)
        }
    }
}

/**
 * A section whose body opens on demand (UX-05, UX-15). The header says whether it is open in words
 * ([openLabel]/[closedLabel]) as well as by its arrow.
 */
@Composable
fun ExpandableSection(
    title: String,
    openLabel: String,
    closedLabel: String,
    modifier: Modifier = Modifier,
    initiallyOpen: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = PolyglotTheme.colors
    var open by rememberSaveable(title) { mutableStateOf(initiallyOpen) }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(PolyglotTheme.spacing.sm)) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(PolyglotTheme.radii.md)).clickable(role = Role.Button) { open = !open }
                .semantics(mergeDescendants = true) { stateDescription = if (open) openLabel else closedLabel }
                .minTouchTarget().padding(vertical = PolyglotTheme.spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(if (open) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, null, tint = c.iconTint)
            Spacer(Modifier.width(PolyglotTheme.spacing.sm))
            Text(title, style = MaterialTheme.typography.titleSmall, color = c.textPrimary, modifier = Modifier.weight(1f))
        }
        if (open) content()
    }
}

/** One primary and an optional secondary action pinned to the bottom edge (UX-05, UX-12). */
@Composable
fun StickyActions(
    primary: String,
    onPrimary: () -> Unit,
    modifier: Modifier = Modifier,
    primaryEnabled: Boolean = true,
    secondary: String? = null,
    onSecondary: (() -> Unit)? = null,
) {
    BottomActionBar(modifier) { ActionPair(primary, onPrimary, secondary, onSecondary, primaryEnabled = primaryEnabled) }
}

/** The surface pinned to the bottom edge that holds a screen's actions, at a readable width on wide windows. */
@Composable
fun BottomActionBar(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().background(PolyglotTheme.colors.surface)) {
        Divider()
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().wrapContentWidth().widthIn(max = PolyglotTheme.spacing.maxContentWidth)
                .padding(horizontal = PolyglotTheme.spacing.gutter, vertical = PolyglotTheme.spacing.sm),
            verticalArrangement = Arrangement.spacedBy(PolyglotTheme.spacing.sm), content = content,
        )
    }
}

/** From this text size on, buttons that share a row are stacked instead, so their words are not broken. */
const val STACK_ACTIONS_FONT_SCALE = 1.5f

@Composable
private fun ActionPair(
    primary: String, onPrimary: () -> Unit, secondary: String?, onSecondary: (() -> Unit)?,
    primaryWeight: Float = 1f, primaryEnabled: Boolean = true,
) {
    if (secondary == null || onSecondary == null) PrimaryButton(primary, onPrimary, Modifier.fillMaxWidth(), enabled = primaryEnabled)
    else if (LocalDensity.current.fontScale >= STACK_ACTIONS_FONT_SCALE) {
        PrimaryButton(primary, onPrimary, Modifier.fillMaxWidth(), enabled = primaryEnabled)
        SecondaryButton(secondary, onSecondary, Modifier.fillMaxWidth())
    } else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(PolyglotTheme.spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        SecondaryButton(secondary, onSecondary, Modifier.weight(1f))
        PrimaryButton(primary, onPrimary, Modifier.weight(primaryWeight), enabled = primaryEnabled)
    }
}

/** A state shown by text and icon, never by colour alone (UX-18, UX-09). */
@Composable
fun StatusChip(kind: StatusKind, text: String, modifier: Modifier = Modifier) {
    val c = PolyglotTheme.colors
    val container = when (kind) {
        StatusKind.SUCCESS -> c.successContainer
        StatusKind.WARNING -> c.warningContainer
        StatusKind.ERROR -> c.errorContainer
        StatusKind.INFO -> c.infoContainer
    }
    Row(
        modifier.clip(RoundedCornerShape(PolyglotTheme.radii.pill)).background(container)
            .padding(horizontal = PolyglotTheme.spacing.sm, vertical = PolyglotTheme.spacing.xs).semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StatusIcon(kind, null, size = 16.dp)
        Spacer(Modifier.width(PolyglotTheme.spacing.xs))
        Text(text, style = MaterialTheme.typography.labelMedium, color = c.textPrimary)
    }
}

/** One line that opens a screen: an icon, its name and an arrow. Several share one card. */
@Composable
fun ListRow(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = PolyglotTheme.colors
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(PolyglotTheme.radii.md)).clickable(role = Role.Button, onClick = onClick).minTouchTarget(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = c.iconTint)
        Spacer(Modifier.width(PolyglotTheme.spacing.md))
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = c.textPrimary)
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = c.iconTintMuted)
    }
}

/** A time of day in one row; tapping it opens a small dialog with an hour and a minute field. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun TimePickerRow(title: String, hour: Int, minute: Int, saveLabel: String, cancelLabel: String, onPick: (hour: Int, minute: Int) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    SettingsRow(title, onClick = { open = true }, trailing = {
        Text("${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}", style = MaterialTheme.typography.titleMedium, color = PolyglotTheme.colors.primary)
    })
    if (open) {
        val state = androidx.compose.material3.rememberTimePickerState(hour, minute, is24Hour = true)
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { open = false }, containerColor = PolyglotTheme.colors.surface,
            title = { Text(title) },
            text = { androidx.compose.material3.TimeInput(state) },
            confirmButton = { QuietButton(saveLabel, { open = false; onPick(state.hour, state.minute) }) },
            dismissButton = { QuietButton(cancelLabel, { open = false }) },
        )
    }
}

/** What a screen shows instead of its content. */
sealed interface ViewState {
    data class Loading(val label: String) : ViewState
    data class Empty(val title: String, val body: String, val action: String? = null, val onAction: (() -> Unit)? = null) : ViewState
    data class Failed(val title: String, val body: String, val retry: String? = null, val onRetry: (() -> Unit)? = null) : ViewState
    data class Offline(val title: String, val body: String, val retry: String? = null, val onRetry: (() -> Unit)? = null) : ViewState
}

/** How long loading stays blank before the placeholder appears, so quick loads do not flash. */
const val LOADING_GRACE_MILLIS = 150L

/** Loading, empty, error and offline in one consistent pattern (UX-21, UX-22). */
@Composable
fun StateView(state: ViewState, modifier: Modifier = Modifier) {
    val illustrationLabel = when (state) {
        is ViewState.Loading -> state.label
        is ViewState.Empty -> state.title
        is ViewState.Failed -> state.title
        is ViewState.Offline -> state.title
    }
    when (state) {
        is ViewState.Loading -> {
            var shown by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { delay(LOADING_GRACE_MILLIS); shown = true }
            if (shown) LoadingPlaceholder(state.label, modifier)
        }
        is ViewState.Empty -> StateMessage(state.title, state.body, modifier,
            illustration = { HeroIllustration(HeroKind.EMPTY_LIBRARY, illustrationLabel, size = 120.dp) }, action = state.action, onAction = state.onAction)
        is ViewState.Failed -> StateMessage(state.title, state.body, modifier,
            illustration = { HeroIllustration(HeroKind.ERROR, illustrationLabel, size = 120.dp) }, action = state.retry, onAction = state.onRetry)
        is ViewState.Offline -> StateMessage(state.title, state.body, modifier,
            illustration = { HeroIllustration(HeroKind.OFFLINE, illustrationLabel, size = 120.dp) }, action = state.retry, onAction = state.onRetry)
    }
}
