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

/*
 * The shared patterns 11-DESIGN-SYSTEM section 4 asks for (UX-23). Screens adopt them in Phase 6
 * (UX-04 verdict bar, UX-05/UX-12 pinned actions, UX-21/UX-22 states); each is built only from the
 * colour and motion tokens.
 */

/**
 * The answer verdict, pinned under the exercise with the button that moves on (UX-04). The state is
 * given by icon and words as well as colour, and is announced politely once.
 */
@Composable
fun VerdictBar(
    kind: StatusKind,
    title: String,
    nextLabel: String,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    detail: String? = null,
) {
    val c = PolyglotTheme.colors
    val (container, edge) = when (kind) {
        StatusKind.SUCCESS -> c.successContainer to c.success
        StatusKind.WARNING -> c.warningContainer to c.warning
        StatusKind.ERROR -> c.errorContainer to c.error
        StatusKind.INFO -> c.infoContainer to c.info
    }
    Column(
        modifier.fillMaxWidth().background(container).border(1.dp, edge).navigationBarsPadding()
            .padding(horizontal = PolyglotTheme.spacing.gutter, vertical = PolyglotTheme.spacing.md),
        verticalArrangement = Arrangement.spacedBy(PolyglotTheme.spacing.sm),
    ) {
        Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }, verticalAlignment = Alignment.CenterVertically) {
            StatusIcon(kind, null, size = 24.dp)
            Spacer(Modifier.width(PolyglotTheme.spacing.sm))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                if (detail != null) Text(detail, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
            }
        }
        PrimaryButton(nextLabel, onNext, Modifier.fillMaxWidth())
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
    val c = PolyglotTheme.colors
    Column(modifier.fillMaxWidth().background(c.surface)) {
        Divider()
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = PolyglotTheme.spacing.gutter, vertical = PolyglotTheme.spacing.sm),
            horizontalArrangement = Arrangement.spacedBy(PolyglotTheme.spacing.sm), verticalAlignment = Alignment.CenterVertically,
        ) {
            if (secondary != null && onSecondary != null) SecondaryButton(secondary, onSecondary, Modifier.weight(1f))
            PrimaryButton(primary, onPrimary, Modifier.weight(1f), enabled = primaryEnabled)
        }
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
