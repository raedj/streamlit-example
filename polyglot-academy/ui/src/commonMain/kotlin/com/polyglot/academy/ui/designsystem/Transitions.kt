package com.polyglot.academy.ui.designsystem

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * Moves between the steps of a flow sideways, in reading direction (MOT-10): a later step comes in from the end
 * side (the right in English, the left in Arabic), an earlier one from the start side. 150 ms; at once with reduced
 * motion. The new step is composed at once, so its keyboard focus is not delayed.
 */
@Composable
fun <S> StepTransition(target: S, order: (S) -> Int, modifier: Modifier = Modifier, content: @Composable (S) -> Unit) {
    val motion = PolyglotTheme.motion
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    AnimatedContent(target, modifier, transitionSpec = {
        if (motion.reduced) EnterTransition.None togetherWith ExitTransition.None
        else {
            val forward = order(targetState) >= order(initialState)
            val side = (if (forward) 1 else -1) * (if (rtl) -1 else 1)
            (slideInHorizontally(motion.tween(MotionToken.SHORT)) { w -> side * w / 5 } + fadeIn(motion.tween(MotionToken.SHORT))) togetherWith
                (slideOutHorizontally(motion.tween(MotionToken.SHORT)) { w -> -side * w / 5 } + fadeOut(motion.tween(MotionToken.MICRO)))
        }
    }, label = "step") { content(it) }
}

/**
 * The score of a finished lesson (MOT-11): the ring fills, the number counts up, and a passed lesson gets a tick
 * drawn in and one short vibration. A quiet moment, no confetti; it is over within 1.2 s, and shown at once with
 * reduced motion. The ring's description carries the score, so the counting number is hidden from screen readers.
 */
@Composable
fun LessonResult(score: Float, passed: Boolean, description: String, label: (Int) -> String, color: Color, modifier: Modifier = Modifier) {
    val motion = PolyglotTheme.motion
    val c = PolyglotTheme.colors
    val pct = (score.coerceIn(0f, 1f) * 100).toInt()
    val count = remember { Animatable(if (motion.reduced) pct.toFloat() else 0f) }
    val tick = remember { Animatable(if (motion.reduced) 1f else 0f) }
    val cues = LocalAnswerCues.current
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(pct, passed) {
        if (passed && cues.haptics) haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        count.animateTo(pct.toFloat(), motion.tween(MotionToken.LONG))
        if (passed) tick.animateTo(1f, motion.tween(MotionToken.LONG))
    }
    Box(modifier) {
        ProgressRing(score, description = description, size = 120.dp, color = color) {
            Text(label(count.value.toInt()), style = PolyglotTheme.learning.stat, modifier = Modifier.clearAndSetSemantics { })
        }
        if (passed) Canvas(Modifier.align(Alignment.BottomEnd).size(34.dp)) {
            val w = size.width
            drawCircle(c.success, w / 2)
            drawCircle(c.card, w / 2, style = Stroke(2.dp.toPx()))
            val full = Path().apply { moveTo(w * 0.28f, w * 0.52f); lineTo(w * 0.44f, w * 0.67f); lineTo(w * 0.73f, w * 0.35f) }
            val part = Path().also { PathMeasure().apply { setPath(full, false); getSegment(0f, length * tick.value, it, true) } }
            drawPath(part, c.onSuccess, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/** A pressed button or card shrinks a little (MOT-14): 0.97 in 100 ms, read only in the layer; none with reduced motion. */
@Composable
fun Modifier.pressScale(source: InteractionSource): Modifier {
    val motion = PolyglotTheme.motion
    if (motion.reduced) return this
    val pressed by source.collectIsPressedAsState()
    val scale = animateFloatAsState(if (pressed) 0.97f else 1f, motion.tween(MotionToken.MICRO))
    return this.graphicsLayer { scaleX = scale.value; scaleY = scale.value }
}
