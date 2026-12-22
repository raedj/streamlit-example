package com.polyglot.academy.ui.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import kotlinx.coroutines.flow.Flow

/** The desktop has no system back. */
@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {}

/** Lets a test play Android's back gesture on the desktop: it receives the handler while one is enabled. */
val LocalBackGestureProbe = compositionLocalOf<((suspend (Flow<Float>) -> Unit)?) -> Unit> { {} }

@Composable
actual fun PlatformBackGesture(enabled: Boolean, onBack: suspend (progress: Flow<Float>) -> Unit) {
    val latest by rememberUpdatedState(onBack)
    LocalBackGestureProbe.current(if (enabled) { progress -> latest(progress) } else null)
}
