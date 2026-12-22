package com.polyglot.academy.ui.app

import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.runtime.Composable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) = BackHandler(enabled, onBack)

@Composable
actual fun PlatformBackGesture(enabled: Boolean, onBack: suspend (progress: Flow<Float>) -> Unit) =
    PredictiveBackHandler(enabled) { events -> onBack(events.map { it.progress }) }
