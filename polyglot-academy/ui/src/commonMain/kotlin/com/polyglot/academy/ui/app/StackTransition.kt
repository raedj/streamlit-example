package com.polyglot.academy.ui.app

import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.animate
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.polyglot.academy.ui.navigation.Route
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/**
 * The transition between screens. Normally it runs by itself when the stack changes; during Android's back gesture
 * the finger drives it, so the screen underneath shows before the learner decides (MOT-15).
 */
@Stable
internal class StackTransition(initial: List<Route>) {
    val state = SeekableTransitionState(initial)
    /** The finger is driving, or the end of its gesture is still playing: the leaving screen slides off the one below. */
    var gesture by mutableStateOf(false)
        private set

    /** The leaving screen moves the way the finger does: right when the swipe began at the left edge. */
    var toTheRight by mutableStateOf(true)
        private set

    suspend fun show(stack: List<Route>) {
        state.animateTo(stack)
        gesture = false
    }

    /** Follows [progress] (0 to 1, or 0 to -1 for a finger moving left) towards [target]; [commit] runs when the finger lets go, nothing changes when it returns. */
    suspend fun follow(progress: Flow<Float>, target: List<Route>, preview: Boolean, scope: CoroutineScope, commit: () -> Unit) {
        try {
            progress.collect { p ->
                if (preview) {
                    if (!gesture) toTheRight = p >= 0f
                    gesture = true
                    state.seekTo(kotlin.math.abs(p).coerceAtMost(1f), target)
                }
            }
        } catch (e: CancellationException) {
            // The gesture was given up: the screen slides back. This coroutine is cancelled, so [scope] plays it.
            if (gesture) scope.launch {
                val here = state.currentState
                animate(state.fraction, 0f) { v, _ -> scope.launch { if (gesture && v > 0f) state.seekTo(v) } }
                state.snapTo(here)
                gesture = false
            }
            throw e
        }
        commit()
    }
}
