package com.polyglot.academy.ui.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import com.polyglot.academy.core.tutor.AvatarMood
import com.polyglot.academy.core.tutor.AvatarMotion
import kotlinx.coroutines.delay
import kotlin.random.Random
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.polyglot.academy.core.model.LanguageCode
import com.polyglot.academy.core.speech.MouthShape
import com.polyglot.academy.core.speech.Visemes
import com.polyglot.academy.core.tutor.Accessory
import com.polyglot.academy.core.tutor.AvatarSpec
import com.polyglot.academy.core.tutor.HairStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class AvatarState { IDLE, LISTENING, THINKING, SPEAKING }

/** Simplified mouth outlines centred under the nose line of the portrait. */
private fun DrawScope.drawMouth(shape: MouthShape, color: Color, w: Float, h: Float) {
    val cx = w * 0.5f
    val cy = h * 0.545f
    fun oval(mw: Float, mh: Float) = drawOval(color, Offset(cx - w * mw / 2, cy - h * mh / 2), Size(w * mw, h * mh))
    when (shape) {
        MouthShape.REST -> oval(0.08f, 0.012f)
        MouthShape.CLOSED -> drawLine(color, Offset(cx - w * 0.045f, cy), Offset(cx + w * 0.045f, cy), w * 0.016f, cap = StrokeCap.Round)
        MouthShape.OPEN -> oval(0.09f, 0.06f)
        MouthShape.WIDE -> oval(0.13f, 0.026f)
        MouthShape.ROUND -> oval(0.055f, 0.048f)
        MouthShape.TEETH -> {
            oval(0.1f, 0.032f)
            drawRect(Color.White, Offset(cx - w * 0.035f, cy - h * 0.016f), Size(w * 0.07f, h * 0.012f))
        }
    }
}

/**
 * Original vector tutor portrait (animated 2D avatar). Drawn from an [AvatarSpec] so every tutor
 * has a distinct look without bitmap assets. It blinks, breathes, nods while listening, shows an
 * expression ([mood]) and moves its mouth from the spoken word ([speakingWord]) or from the
 * loudness of streamed audio ([mouthLevel]). All motion stops when reduced motion is enabled; the
 * state is also conveyed by text elsewhere in the UI.
 */
@Composable
fun TutorAvatar(
    spec: AvatarSpec, description: String, modifier: Modifier = Modifier, size: Dp = 64.dp, state: AvatarState = AvatarState.IDLE,
    /** The word the speech engine reports it is saying; drives approximate mouth shapes. */
    speakingWord: String? = null,
    language: LanguageCode = LanguageCode.ENGLISH,
    mood: AvatarMood = AvatarMood.NEUTRAL,
    /** Loudness (0..1) of the audio being played, e.g. in a live call. */
    mouthLevel: Float? = null,
    /** Idle breathing and blinking; off by default for small list thumbnails. */
    lively: Boolean = size >= 72.dp || state != AvatarState.IDLE,
    /** The model is running on this device: the thinking dots stand still and leave the processor to it (NEW-06). */
    thinkingStill: Boolean = false,
    /** Where [speakingWord] starts in the text, so a word said twice moves the mouth twice (MOT-08). */
    speakingAt: Int = -1,
    /** The speech rate, so the mouth keeps pace with slowed-down speech (MOT-08). */
    speechRate: Float = 1f,
) {
    MotionProbe("avatar")
    val reduced = PolyglotTheme.motion.reduced
    val motion = PolyglotTheme.motion
    // Every moving value below is read only inside the Canvas, so it redraws the avatar without recomposing it (MOT-03).
    val animate = !reduced && (state == AvatarState.LISTENING || state == AvatarState.SPEAKING)
    val talk = if (animate) rememberInfiniteTransition().animateFloat(0f, 1f, motion.loop(if (state == AvatarState.SPEAKING) MotionLoops.AVATAR_TALK else MotionLoops.AVATAR_LISTEN)) else null
    // Thinking dots move 8 steps a second instead of every frame, and not at all when the model runs here (NEW-06).
    val dots = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(state, reduced, thinkingStill) {
        if (state != AvatarState.THINKING || reduced || thinkingStill) return@LaunchedEffect
        var step = 0
        while (true) { delay(MotionLoops.THINKING_STEP.toLong()); step++; dots.floatValue = (step % 8) / 8f }
    }
    // Breathing: three breaths at rest and then still, blinking only (MOT-17); it keeps going while listening or
    // speaking, and pauses while thinking, where the dots show the state.
    val phase = remember { Animatable(0f) }
    LaunchedEffect(state, lively, reduced) {
        if (reduced || !lively || state == AvatarState.THINKING) { phase.snapTo(0f); return@LaunchedEffect }
        val period = if (state == AvatarState.IDLE) MotionLoops.AVATAR_DRIFT_IDLE else MotionLoops.AVATAR_DRIFT
        var breaths = 0
        while (state != AvatarState.IDLE || breaths < AvatarMotion.IDLE_BREATHS) {
            phase.animateTo(1f, motion.linear(((1f - phase.value) * period).toInt().coerceAtLeast(1)))
            phase.snapTo(0f)
            breaths++
        }
    }
    var blink by remember { mutableStateOf(false) }
    LaunchedEffect(reduced, lively) {
        if (reduced || !lively) return@LaunchedEffect
        while (true) { delay(AvatarMotion.nextBlinkDelay(Random.nextDouble())); blink = true; delay(AvatarMotion.BLINK_MILLIS); blink = false }
    }
    // Step through the current word's mouth shapes once, at the pace of the speech, and end at rest.
    val wordPhase = remember(speakingWord, speakingAt) { Animatable(0f) }
    LaunchedEffect(speakingWord, speakingAt) {
        val steps = speakingWord?.let { Visemes.shapes(it, language).size } ?: 0
        if (steps > 0 && !reduced) wordPhase.animateTo(1f, motion.linear(Visemes.durationMillis(steps, speechRate)))
    }
    // Audio-driven mouth: smoothed so it opens quickly and closes gently.
    val levelAnim = remember { Animatable(0f) }
    LaunchedEffect(mouthLevel, state) {
        val target = if (state == AvatarState.SPEAKING && mouthLevel != null && !reduced) AvatarMotion.mouthOpening(mouthLevel) else 0f
        levelAnim.animateTo(target, androidx.compose.animation.core.tween(if (target > levelAnim.value) MotionLoops.MOUTH_OPEN else MotionLoops.MOUTH_CLOSE))
    }
    val wordShapes = state == AvatarState.SPEAKING && speakingWord != null && !reduced && mouthLevel == null
    val face = if (state == AvatarState.THINKING) AvatarMood.THINKING else mood
    Canvas(modifier.size(size).semantics { contentDescription = description }) {
        val t = if (state == AvatarState.THINKING) dots.floatValue else talk?.value ?: 0f
        val pose = AvatarMotion.pose(state == AvatarState.LISTENING, state == AvatarState.SPEAKING, phase.value)
        val mouth = if (wordShapes) Visemes.shapeAt(speakingWord, language, wordPhase.value) else null
        val w = this.size.width; val h = this.size.height
        val accent = Color(spec.accentColor)
        // Backdrop disc.
        drawCircle(accent.copy(alpha = 0.18f), radius = w / 2)
        if (state == AvatarState.LISTENING) drawCircle(accent.copy(alpha = 0.35f + 0.3f * t), radius = w / 2 - 1.5f, style = Stroke(w * 0.05f))
        clipPath(Path().apply { addOval(androidx.compose.ui.geometry.Rect(0f, 0f, w, h)) }) {
            // Shoulders / clothing (rise slightly with breathing).
            val breathe = pose.bob * h * 0.4f
            val skin = Color(spec.skinTone)
            drawBackHair(spec, w, h)
            translate(top = breathe) { drawBody(spec, accent, skin, w, h) }
            translate(top = pose.bob * h) {
                rotate(pose.tiltDegrees, Offset(w * 0.5f, h * 0.62f)) {
                    drawHead(spec, skin, w, h, state, face, blink, mouth, levelAnim.value, mouthLevel != null, t)
                }
            }
        }
        if (state == AvatarState.THINKING) {
            for (i in 0..2) drawCircle(accent.copy(alpha = 0.4f + 0.6f * ((t + i / 3f) % 1f)), w * 0.035f, Offset(w * (0.72f + i * 0.08f), h * 0.14f))
        }
    }
}

// Fixed on purpose: a portrait keeps its colours in light and dark mode, like a photo.
private val FRAME = Color(0xFF263238)
private val GOLD = Color(0xFFE6B422)
private val SIDES = listOf(-1, 1)

/** The same colour in shadow: necks, ears, folds. */
private fun shadeOf(c: Color, by: Float = 0.14f) = androidx.compose.ui.graphics.lerp(c, Color(0xFF3A1F14), by)

/** Temples, cheeks and a soft jaw, between 0.3 and 0.7 of the width. */
private fun facePath(w: Float, h: Float) = Path().apply {
    moveTo(w * 0.5f, h * 0.19f)
    cubicTo(w * 0.63f, h * 0.19f, w * 0.702f, h * 0.28f, w * 0.7f, h * 0.41f)
    cubicTo(w * 0.699f, h * 0.52f, w * 0.665f, h * 0.585f, w * 0.59f, h * 0.638f)
    cubicTo(w * 0.545f, h * 0.668f, w * 0.455f, h * 0.668f, w * 0.41f, h * 0.638f)
    cubicTo(w * 0.335f, h * 0.585f, w * 0.301f, h * 0.52f, w * 0.3f, h * 0.41f)
    cubicTo(w * 0.298f, h * 0.28f, w * 0.37f, h * 0.19f, w * 0.5f, h * 0.19f)
    close()
}

/** Mirrors [half], drawn for the right side, so both sides of the hair match. */
private fun DrawScope.bothSides(w: Float, color: Color, half: Path.() -> Unit) {
    val right = Path().apply(half)
    drawPath(right, color)
    drawPath(Path().apply { addPath(right); transform(androidx.compose.ui.graphics.Matrix().apply { translate(w, 0f); scale(-1f, 1f) }) }, color)
}

/** What hangs behind the neck and shoulders. */
private fun DrawScope.drawBackHair(spec: AvatarSpec, w: Float, h: Float) {
    val hair = shadeOf(Color(spec.hairColor), 0.2f)
    when (spec.hairStyle) {
        HairStyle.LONG -> bothSides(w, hair) {
            moveTo(w * 0.5f, h * 0.15f); cubicTo(w * 0.7f, h * 0.14f, w * 0.78f, h * 0.3f, w * 0.765f, h * 0.5f)
            cubicTo(w * 0.76f, h * 0.65f, w * 0.79f, h * 0.76f, w * 0.75f, h * 0.84f); lineTo(w * 0.5f, h * 0.84f); close()
        }
        HairStyle.WAVY -> bothSides(w, hair) {
            moveTo(w * 0.5f, h * 0.14f); cubicTo(w * 0.7f, h * 0.12f, w * 0.79f, h * 0.24f, w * 0.765f, h * 0.36f)
            cubicTo(w * 0.83f, h * 0.44f, w * 0.77f, h * 0.52f, w * 0.79f, h * 0.6f); cubicTo(w * 0.84f, h * 0.7f, w * 0.77f, h * 0.76f, w * 0.72f, h * 0.8f); lineTo(w * 0.5f, h * 0.8f); close()
        }
        HairStyle.BOB -> bothSides(w, hair) {
            moveTo(w * 0.5f, h * 0.15f); cubicTo(w * 0.72f, h * 0.14f, w * 0.775f, h * 0.32f, w * 0.765f, h * 0.55f)
            quadraticTo(w * 0.74f, h * 0.645f, w * 0.64f, h * 0.64f); lineTo(w * 0.5f, h * 0.6f); close()
        }
        HairStyle.CURLY -> for (i in 0..8) {
            val a = PI + PI * i / 8
            drawCircle(hair, w * 0.085f, Offset(w * (0.5f + 0.2f * cos(a).toFloat()), h * (0.33f + 0.17f * sin(a).toFloat())))
        }
        else -> {}
    }
}

/** Shoulders, neck and what is worn there. */
private fun DrawScope.drawBody(spec: AvatarSpec, accent: Color, skin: Color, w: Float, h: Float) {
    drawPath(Path().apply {
        moveTo(w * 0.42f, h * 0.7f); cubicTo(w * 0.3f, h * 0.74f, w * 0.15f, h * 0.76f, w * 0.1f, h * 1.05f)
        lineTo(w * 0.9f, h * 1.05f); cubicTo(w * 0.85f, h * 0.76f, w * 0.7f, h * 0.74f, w * 0.58f, h * 0.7f); close()
    }, if (spec.hairStyle == HairStyle.HIJAB) shadeOf(accent, 0.5f) else accent)
    if (spec.hairStyle == HairStyle.HIJAB) {
        // The cloth falls over the shoulders and hides the neck.
        drawPath(Path().apply {
            moveTo(w * 0.25f, h * 0.48f); cubicTo(w * 0.27f, h * 0.64f, w * 0.25f, h * 0.73f, w * 0.17f, h * 0.81f)
            cubicTo(w * 0.28f, h * 0.87f, w * 0.4f, h * 0.93f, w * 0.52f, h * 0.97f); cubicTo(w * 0.63f, h * 0.93f, w * 0.73f, h * 0.87f, w * 0.83f, h * 0.81f)
            cubicTo(w * 0.75f, h * 0.73f, w * 0.73f, h * 0.64f, w * 0.75f, h * 0.48f); close()
        }, accent)
        // Folds: under the chin, and where one end crosses over the other.
        val fold = Stroke(w * 0.011f, cap = StrokeCap.Round)
        drawPath(Path().apply { moveTo(w * 0.3f, h * 0.66f); quadraticTo(w * 0.42f, h * 0.79f, w * 0.63f, h * 0.755f) }, shadeOf(accent, 0.35f), style = fold)
        drawPath(Path().apply { moveTo(w * 0.7f, h * 0.67f); quadraticTo(w * 0.6f, h * 0.82f, w * 0.34f, h * 0.875f) }, shadeOf(accent, 0.35f), style = fold)
        return
    }
    drawPath(Path().apply {
        moveTo(w * 0.435f, h * 0.58f); lineTo(w * 0.435f, h * 0.69f); quadraticTo(w * 0.5f, h * 0.8f, w * 0.565f, h * 0.69f); lineTo(w * 0.565f, h * 0.58f); close()
    }, shadeOf(skin))
    val fold = shadeOf(accent, 0.28f)
    when (spec.accessory) {
        Accessory.TIE -> {
            // A white collar, the knot and the tie.
            bothSides(w, Color.White) { moveTo(w * 0.5f, h * 0.775f); lineTo(w * 0.57f, h * 0.68f); lineTo(w * 0.62f, h * 0.745f); lineTo(w * 0.56f, h * 0.83f); close() }
            drawPath(Path().apply { moveTo(w * 0.475f, h * 0.765f); lineTo(w * 0.525f, h * 0.765f); lineTo(w * 0.513f, h * 0.81f); lineTo(w * 0.535f, h); lineTo(w * 0.465f, h); lineTo(w * 0.487f, h * 0.81f); close() }, FRAME)
        }
        Accessory.SCARF -> {
            val cloth = androidx.compose.ui.graphics.lerp(accent, Color.White, 0.55f)
            drawPath(Path().apply {
                moveTo(w * 0.385f, h * 0.665f); quadraticTo(w * 0.5f, h * 0.75f, w * 0.615f, h * 0.665f); quadraticTo(w * 0.67f, h * 0.71f, w * 0.635f, h * 0.755f)
                quadraticTo(w * 0.5f, h * 0.84f, w * 0.365f, h * 0.755f); quadraticTo(w * 0.33f, h * 0.71f, w * 0.385f, h * 0.665f); close()
            }, cloth)
            drawPath(Path().apply { moveTo(w * 0.56f, h * 0.775f); lineTo(w * 0.635f, h * 0.75f); lineTo(w * 0.665f, h * 0.93f); lineTo(w * 0.575f, h * 0.95f); close() }, shadeOf(cloth, 0.12f))
            drawPath(Path().apply { moveTo(w * 0.4f, h * 0.725f); quadraticTo(w * 0.5f, h * 0.785f, w * 0.6f, h * 0.725f) }, shadeOf(cloth, 0.25f), style = Stroke(w * 0.01f, cap = StrokeCap.Round))
        }
        // A round neckline.
        else -> drawPath(Path().apply { moveTo(w * 0.42f, h * 0.7f); quadraticTo(w * 0.5f, h * 0.835f, w * 0.58f, h * 0.7f) }, fold, style = Stroke(w * 0.022f, cap = StrokeCap.Round))
    }
}

/** The hairline over the forehead, or the beard, or the edge of the headscarf. */
private fun DrawScope.drawFrontHair(spec: AvatarSpec, hair: Color, w: Float, h: Float) {
    when (spec.hairStyle) {
        HairStyle.SHORT -> drawPath(Path().apply {
            // Short at the sides, longer on top and combed to one side.
            moveTo(w * 0.293f, h * 0.41f); cubicTo(w * 0.26f, h * 0.26f, w * 0.33f, h * 0.12f, w * 0.52f, h * 0.125f)
            cubicTo(w * 0.68f, h * 0.12f, w * 0.745f, h * 0.25f, w * 0.707f, h * 0.41f); cubicTo(w * 0.69f, h * 0.37f, w * 0.69f, h * 0.33f, w * 0.672f, h * 0.3f)
            cubicTo(w * 0.59f, h * 0.31f, w * 0.48f, h * 0.29f, w * 0.41f, h * 0.245f); cubicTo(w * 0.36f, h * 0.27f, w * 0.315f, h * 0.32f, w * 0.293f, h * 0.41f); close()
        }, hair)
        HairStyle.LONG -> drawPath(Path().apply {
            // A side parting; the hair falls past the cheeks.
            moveTo(w * 0.44f, h * 0.2f); cubicTo(w * 0.4f, h * 0.29f, w * 0.33f, h * 0.33f, w * 0.315f, h * 0.42f); cubicTo(w * 0.3f, h * 0.53f, w * 0.31f, h * 0.6f, w * 0.275f, h * 0.68f)
            cubicTo(w * 0.21f, h * 0.54f, w * 0.21f, h * 0.14f, w * 0.5f, h * 0.13f); cubicTo(w * 0.79f, h * 0.14f, w * 0.79f, h * 0.54f, w * 0.725f, h * 0.68f)
            cubicTo(w * 0.69f, h * 0.6f, w * 0.71f, h * 0.5f, w * 0.685f, h * 0.4f); cubicTo(w * 0.62f, h * 0.35f, w * 0.52f, h * 0.31f, w * 0.44f, h * 0.2f); close()
        }, hair)
        HairStyle.BOB -> drawPath(Path().apply {
            // A straight fringe above the eyebrows.
            moveTo(w * 0.315f, h * 0.335f); quadraticTo(w * 0.5f, h * 0.3f, w * 0.685f, h * 0.335f); cubicTo(w * 0.7f, h * 0.43f, w * 0.7f, h * 0.52f, w * 0.68f, h * 0.6f)
            quadraticTo(w * 0.76f, h * 0.61f, w * 0.76f, h * 0.5f); cubicTo(w * 0.78f, h * 0.26f, w * 0.69f, h * 0.13f, w * 0.5f, h * 0.13f)
            cubicTo(w * 0.31f, h * 0.13f, w * 0.22f, h * 0.26f, w * 0.24f, h * 0.5f); quadraticTo(w * 0.24f, h * 0.61f, w * 0.32f, h * 0.6f)
            cubicTo(w * 0.3f, h * 0.52f, w * 0.3f, h * 0.43f, w * 0.315f, h * 0.335f); close()
        }, hair)
        HairStyle.WAVY -> bothSides(w, hair) {
            // A middle parting with waves on both sides.
            moveTo(w * 0.5f, h * 0.13f); cubicTo(w * 0.69f, h * 0.11f, w * 0.77f, h * 0.24f, w * 0.745f, h * 0.36f); cubicTo(w * 0.79f, h * 0.43f, w * 0.735f, h * 0.49f, w * 0.75f, h * 0.57f)
            cubicTo(w * 0.69f, h * 0.53f, w * 0.71f, h * 0.44f, w * 0.68f, h * 0.38f); cubicTo(w * 0.6f, h * 0.36f, w * 0.53f, h * 0.29f, w * 0.5f, h * 0.2f); close()
        }
        HairStyle.CURLY -> for (i in 0..6) drawCircle(hair, w * 0.062f, Offset(w * (0.33f + i * 0.0567f), h * (0.255f - 0.055f * sin(PI * i / 6).toFloat())))
        HairStyle.BUN -> {
            drawCircle(hair, w * 0.085f, Offset(w * 0.5f, h * 0.105f)); drawCircle(shadeOf(hair, 0.35f), w * 0.05f, Offset(w * 0.5f, h * 0.105f), style = Stroke(w * 0.008f))
            drawPath(Path().apply {
                moveTo(w * 0.293f, h * 0.41f); cubicTo(w * 0.27f, h * 0.24f, w * 0.36f, h * 0.135f, w * 0.5f, h * 0.135f); cubicTo(w * 0.64f, h * 0.135f, w * 0.73f, h * 0.24f, w * 0.707f, h * 0.41f)
                cubicTo(w * 0.69f, h * 0.29f, w * 0.6f, h * 0.25f, w * 0.5f, h * 0.25f); cubicTo(w * 0.4f, h * 0.25f, w * 0.31f, h * 0.29f, w * 0.293f, h * 0.41f); close()
            }, hair)
        }
        HairStyle.BALD_BEARD -> {
            // Side hair, and a trimmed beard that leaves the mouth free.
            bothSides(w, hair) { moveTo(w * 0.69f, h * 0.29f); quadraticTo(w * 0.735f, h * 0.35f, w * 0.707f, h * 0.44f); lineTo(w * 0.69f, h * 0.42f); close() }
            drawPath(Path().apply {
                moveTo(w * 0.302f, h * 0.44f); cubicTo(w * 0.305f, h * 0.56f, w * 0.345f, h * 0.62f, w * 0.41f, h * 0.655f); cubicTo(w * 0.455f, h * 0.69f, w * 0.545f, h * 0.69f, w * 0.59f, h * 0.655f)
                cubicTo(w * 0.655f, h * 0.62f, w * 0.695f, h * 0.56f, w * 0.698f, h * 0.44f); cubicTo(w * 0.67f, h * 0.49f, w * 0.64f, h * 0.505f, w * 0.585f, h * 0.51f)
                quadraticTo(w * 0.5f, h * 0.495f, w * 0.415f, h * 0.51f); cubicTo(w * 0.36f, h * 0.505f, w * 0.33f, h * 0.49f, w * 0.302f, h * 0.44f); close()
                // The mouth's opening.
                moveTo(w * 0.42f, h * 0.55f); quadraticTo(w * 0.5f, h * 0.505f, w * 0.58f, h * 0.55f); quadraticTo(w * 0.5f, h * 0.625f, w * 0.42f, h * 0.55f); close()
                fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd
            }, hair)
        }
        HairStyle.HIJAB -> drawPath(Path().apply {
            // Cloth around the face; the face shows through the opening.
            moveTo(w * 0.5f, h * 0.12f); cubicTo(w * 0.7f, h * 0.12f, w * 0.775f, h * 0.28f, w * 0.755f, h * 0.45f); cubicTo(w * 0.745f, h * 0.6f, w * 0.68f, h * 0.71f, w * 0.5f, h * 0.73f)
            cubicTo(w * 0.32f, h * 0.71f, w * 0.255f, h * 0.6f, w * 0.245f, h * 0.45f); cubicTo(w * 0.225f, h * 0.28f, w * 0.3f, h * 0.12f, w * 0.5f, h * 0.12f); close()
            moveTo(w * 0.5f, h * 0.255f); cubicTo(w * 0.61f, h * 0.255f, w * 0.672f, h * 0.31f, w * 0.672f, h * 0.41f); cubicTo(w * 0.672f, h * 0.52f, w * 0.62f, h * 0.63f, w * 0.5f, h * 0.64f)
            cubicTo(w * 0.38f, h * 0.63f, w * 0.328f, h * 0.52f, w * 0.328f, h * 0.41f); cubicTo(w * 0.328f, h * 0.31f, w * 0.39f, h * 0.255f, w * 0.5f, h * 0.255f); close()
            fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd
        }, Color(spec.accentColor))
    }
}

private fun DrawScope.drawHead(
    spec: AvatarSpec, skin: Color, w: Float, h: Float, state: AvatarState, mood: AvatarMood, blink: Boolean,
    mouth: MouthShape?, level: Float, audioDriven: Boolean, t: Float,
) {
    val hair = Color(spec.hairColor)
    val shade = shadeOf(skin)
    if (spec.hairStyle != HairStyle.HIJAB) for (side in SIDES) {
        drawOval(skin, Offset(w * (0.5f + side * 0.2f - 0.03f), h * 0.39f), Size(w * 0.06f, h * 0.1f))
        drawOval(shade, Offset(w * (0.5f + side * 0.2f - 0.013f), h * 0.415f), Size(w * 0.026f, h * 0.05f))
    }
    drawPath(facePath(w, h), skin)
    drawFrontHair(spec, hair, w, h)
    // The nose is one line, in the skin's own shade.
    drawPath(Path().apply { moveTo(w * 0.503f, h * 0.44f); quadraticTo(w * 0.478f, h * 0.492f, w * 0.508f, h * 0.496f) }, shade, style = Stroke(w * 0.012f, cap = StrokeCap.Round))
    // Eyes: look up while thinking, slightly toward the learner while listening; blink now and then.
    val eyeY = h * when { mood == AvatarMood.THINKING -> 0.40f; mood == AvatarMood.SURPRISED -> 0.415f; else -> 0.42f }
    val gaze = if (state == AvatarState.LISTENING) w * 0.006f else 0f
    val eye = Color(0xFF1F2328)
    val browColor = hair.takeIf { spec.hairStyle != HairStyle.BALD_BEARD } ?: Color(0xFF3A2E28)
    for (x in listOf(0.43f, 0.57f)) {
        val c = Offset(w * x + gaze, eyeY)
        if (blink) drawLine(eye, Offset(c.x - w * 0.022f, c.y), Offset(c.x + w * 0.022f, c.y), w * 0.012f, cap = StrokeCap.Round)
        else {
            drawCircle(eye, w * if (mood == AvatarMood.SURPRISED) 0.026f else 0.022f, c)
            drawCircle(Color.White.copy(alpha = 0.85f), w * 0.007f, Offset(c.x + w * 0.007f, c.y - h * 0.007f))
        }
        // Eyebrows carry most of the expression.
        val inner = if (x < 0.5f) 1f else -1f
        val lift = when (mood) { AvatarMood.SURPRISED -> 0.03f; AvatarMood.HAPPY -> 0.012f; else -> 0f }
        val innerLift = when (mood) { AvatarMood.ENCOURAGING -> 0.012f; AvatarMood.THINKING -> if (x < 0.5f) 0.02f else -0.004f; else -> 0f }
        val by = eyeY - h * (0.055f + lift)
        // Thicker towards the nose, ending in a point.
        val outer = Offset(c.x - w * 0.042f * inner, by + h * 0.006f); val nose = Offset(c.x + w * 0.03f * inner, by - h * innerLift)
        drawPath(Path().apply {
            moveTo(outer.x, outer.y)
            quadraticTo(c.x - w * 0.01f * inner, minOf(outer.y, nose.y) - h * 0.02f, nose.x, nose.y - h * 0.007f)
            lineTo(nose.x, nose.y + h * 0.008f)
            quadraticTo(c.x - w * 0.01f * inner, minOf(outer.y, nose.y) - h * 0.003f, outer.x, outer.y)
            close()
        }, browColor)
    }
    if (spec.accessory == Accessory.GLASSES) {
        val g = Stroke(w * 0.012f)
        for (x in listOf(0.43f, 0.57f)) {
            drawRoundRect(Color.White.copy(alpha = 0.16f), Offset(w * (x - 0.054f), eyeY - h * 0.042f), Size(w * 0.108f, h * 0.088f), CornerRadius(w * 0.035f))
            drawRoundRect(FRAME, Offset(w * (x - 0.054f), eyeY - h * 0.042f), Size(w * 0.108f, h * 0.088f), CornerRadius(w * 0.035f), style = g)
        }
        drawLine(FRAME, Offset(w * 0.484f, eyeY - h * 0.008f), Offset(w * 0.516f, eyeY - h * 0.008f), w * 0.012f)
        for (side in SIDES) drawLine(FRAME, Offset(w * (0.5f + side * 0.124f), eyeY - h * 0.01f), Offset(w * (0.5f + side * 0.195f), eyeY), w * 0.01f)
    }
    if (spec.accessory == Accessory.EARRINGS && spec.hairStyle != HairStyle.HIJAB) {
        for (side in SIDES) drawCircle(GOLD, w * 0.017f, Offset(w * (0.5f + side * 0.205f), h * 0.505f))
    }
    if (mood == AvatarMood.HAPPY) {
        drawCircle(Color(0xFFE57373).copy(alpha = 0.28f), w * 0.035f, Offset(w * 0.38f, h * 0.5f))
        drawCircle(Color(0xFFE57373).copy(alpha = 0.28f), w * 0.035f, Offset(w * 0.62f, h * 0.5f))
    }
    // Mouth: audio loudness in live calls, word shapes from TTS progress, a simple rhythm otherwise.
    val mouthColor = Color(0xFF8A3B3B)
    when {
        state == AvatarState.SPEAKING && audioDriven -> {
            val open = h * (0.012f + 0.06f * level)
            drawOval(mouthColor, Offset(w * (0.455f - 0.01f * level), h * 0.545f - open / 2), Size(w * (0.09f + 0.02f * level), open))
        }
        mouth != null -> drawMouth(mouth, mouthColor, w, h)
        state == AvatarState.SPEAKING -> {
            val open = h * (0.015f + 0.035f * t)
            drawOval(mouthColor, Offset(w * 0.455f, h * 0.53f), Size(w * 0.09f, open))
        }
        mood == AvatarMood.SURPRISED -> drawOval(mouthColor, Offset(w * 0.475f, h * 0.525f), Size(w * 0.05f, h * 0.045f))
        mood == AvatarMood.THINKING -> drawLine(mouthColor, Offset(w * 0.46f, h * 0.55f), Offset(w * 0.54f, h * 0.54f), w * 0.016f, cap = StrokeCap.Round)
        else -> {
            val big = mood == AvatarMood.HAPPY
            drawArc(mouthColor, if (big) 10f else 20f, if (big) 160f else 140f, false, Offset(w * (if (big) 0.425f else 0.44f), h * 0.49f),
                Size(w * (if (big) 0.15f else 0.12f), h * (if (big) 0.085f else 0.07f)), style = Stroke(w * 0.016f, cap = StrokeCap.Round))
        }
    }
    if (spec.accessory == Accessory.HEADPHONES) {
        val s = Stroke(w * 0.035f, cap = StrokeCap.Round)
        drawArc(FRAME, 188f, 164f, false, Offset(w * 0.255f, h * 0.1f), Size(w * 0.49f, h * 0.6f), style = s)
        for (side in SIDES) {
            drawRoundRect(FRAME, Offset(w * (0.5f + side * 0.235f - 0.037f), h * 0.36f), Size(w * 0.074f, h * 0.14f), CornerRadius(w * 0.032f))
            drawRoundRect(Color(spec.accentColor), Offset(w * (0.5f + side * 0.245f - 0.016f), h * 0.39f), Size(w * 0.032f, h * 0.08f), CornerRadius(w * 0.016f))
        }
    }
}

enum class HeroKind { WELCOME, REVIEW_DONE, EMPTY_LIBRARY, SUCCESS, PRIVACY, OFFLINE, ERROR, MICROPHONE, PLAN, ANALYTICS_EMPTY, RELAX }

/** Original line-and-shape illustrations for onboarding and empty/error states. */
@Composable
fun HeroIllustration(kind: HeroKind, description: String, modifier: Modifier = Modifier, size: Dp = 160.dp) {
    val c = PolyglotTheme.colors
    val measurer = rememberTextMeasurer()
    Canvas(modifier.size(size).semantics { contentDescription = description }) {
        val w = this.size.width; val h = this.size.height
        drawCircle(c.primaryContainer.copy(alpha = if (c.isDark) 0.5f else 0.8f), w * 0.42f, Offset(w / 2, h / 2))
        when (kind) {
            HeroKind.WELCOME -> {
                // The languages being taught (English, Mandarin, Malay "Hai") and the learner's Arabic (ART-05).
                // Each bubble's letters use the matching on-colour, so they stay readable in dark mode (ART-03).
                val bubbles = listOf(Bubble("Aa", c.primary, c.onPrimary, Offset(0.3f, 0.36f)), Bubble("ع", c.secondary, c.onSecondary, Offset(0.68f, 0.32f)),
                    Bubble("中", c.accent, c.onAccent, Offset(0.36f, 0.68f)), Bubble("Hai", c.info, c.onInfo, Offset(0.7f, 0.66f)))
                bubbles.forEach { b -> speechBubble(Offset(w * b.at.x, h * b.at.y), w * 0.15f, b.fill) ; drawLabel(measurer, b.text, Offset(w * b.at.x, h * b.at.y), (w * 0.09f).toSp(), b.ink) }
            }
            HeroKind.REVIEW_DONE, HeroKind.SUCCESS -> {
                drawStar(Offset(w / 2, h * 0.47f), w * 0.22f, c.accent)
                drawArc(c.success, 200f, 140f, false, Offset(w * 0.22f, h * 0.55f), Size(w * 0.56f, h * 0.3f), style = Stroke(w * 0.03f, cap = StrokeCap.Round))
            }
            HeroKind.EMPTY_LIBRARY -> {
                for (i in 0..2) drawRoundRect(listOf(c.primary, c.secondary, c.accent)[i], Offset(w * (0.3f + i * 0.08f), h * (0.28f + i * 0.05f)), Size(w * 0.3f, h * 0.4f), CornerRadius(w * 0.03f), alpha = 0.85f)
                for (i in 0..3) drawLine(c.onAccent, Offset(w * 0.5f, h * (0.46f + i * 0.06f)), Offset(w * 0.68f, h * (0.46f + i * 0.06f)), w * 0.012f)
            }
            HeroKind.PRIVACY -> {
                val shield = Path().apply {
                    moveTo(w * 0.5f, h * 0.22f); lineTo(w * 0.72f, h * 0.3f); lineTo(w * 0.7f, h * 0.55f)
                    quadraticTo(w * 0.66f, h * 0.72f, w * 0.5f, h * 0.8f); quadraticTo(w * 0.34f, h * 0.72f, w * 0.3f, h * 0.55f); lineTo(w * 0.28f, h * 0.3f); close()
                }
                drawPath(shield, c.primary)
                drawRoundRect(c.onPrimary, Offset(w * 0.42f, h * 0.48f), Size(w * 0.16f, h * 0.14f), CornerRadius(w * 0.02f))
                drawArc(c.onPrimary, 180f, 180f, false, Offset(w * 0.445f, h * 0.4f), Size(w * 0.11f, h * 0.14f), style = Stroke(w * 0.025f))
            }
            HeroKind.OFFLINE -> {
                drawCircle(c.textMuted, w * 0.1f, Offset(w * 0.42f, h * 0.5f)); drawCircle(c.textMuted, w * 0.13f, Offset(w * 0.56f, h * 0.45f))
                drawRoundRect(c.textMuted, Offset(w * 0.32f, h * 0.48f), Size(w * 0.4f, h * 0.12f), CornerRadius(w * 0.06f))
                drawLine(c.error, Offset(w * 0.28f, h * 0.28f), Offset(w * 0.72f, h * 0.72f), w * 0.035f, StrokeCap.Round)
            }
            HeroKind.ERROR -> {
                drawCircle(c.error, w * 0.2f, Offset(w / 2, h / 2))
                drawLine(c.onError, Offset(w * 0.5f, h * 0.38f), Offset(w * 0.5f, h * 0.53f), w * 0.04f, StrokeCap.Round)
                drawCircle(c.onError, w * 0.025f, Offset(w * 0.5f, h * 0.61f))
            }
            HeroKind.MICROPHONE -> {
                drawRoundRect(c.primary, Offset(w * 0.42f, h * 0.24f), Size(w * 0.16f, h * 0.32f), CornerRadius(w * 0.08f))
                drawArc(c.primary, 0f, 180f, false, Offset(w * 0.34f, h * 0.36f), Size(w * 0.32f, h * 0.28f), style = Stroke(w * 0.03f, cap = StrokeCap.Round))
                drawLine(c.primary, Offset(w * 0.5f, h * 0.64f), Offset(w * 0.5f, h * 0.74f), w * 0.03f)
                for (i in 1..2) drawArc(c.secondary.copy(alpha = 0.6f / i), -40f, 80f, false, Offset(w * (0.5f - 0.1f - i * 0.08f), h * (0.4f - i * 0.08f)), Size(w * (0.2f + i * 0.16f), h * (0.2f + i * 0.16f)), style = Stroke(w * 0.02f, cap = StrokeCap.Round))
            }
            HeroKind.PLAN -> {
                drawRoundRect(c.card, Offset(w * 0.28f, h * 0.24f), Size(w * 0.44f, h * 0.52f), CornerRadius(w * 0.04f))
                drawRoundRect(c.primary, Offset(w * 0.28f, h * 0.24f), Size(w * 0.44f, h * 0.1f), CornerRadius(w * 0.04f))
                for (r in 0..2) for (col in 0..2) drawCircle(if (r * 3 + col < 5) c.success else c.border, w * 0.03f, Offset(w * (0.38f + col * 0.12f), h * (0.45f + r * 0.1f)))
            }
            HeroKind.ANALYTICS_EMPTY -> {
                listOf(0.25f, 0.4f, 0.32f, 0.5f).forEachIndexed { i, v ->
                    drawRoundRect(c.chartSeries[i % c.chartSeries.size].copy(alpha = 0.35f), Offset(w * (0.3f + i * 0.11f), h * (0.72f - v)), Size(w * 0.08f, h * v), CornerRadius(w * 0.02f))
                }
                drawLine(c.textMuted, Offset(w * 0.26f, h * 0.73f), Offset(w * 0.76f, h * 0.73f), w * 0.012f)
            }
            HeroKind.RELAX -> {
                for (i in 0..2) drawCircle(c.primary.copy(alpha = 0.25f + i * 0.2f), w * (0.28f - i * 0.07f), Offset(w / 2, h / 2))
            }
        }
    }
}

private class Bubble(val text: String, val fill: Color, val ink: Color, val at: Offset)

private fun DrawScope.speechBubble(center: Offset, r: Float, color: Color) {
    drawCircle(color, r, center)
    val tail = Path().apply { moveTo(center.x - r * 0.3f, center.y + r * 0.8f); lineTo(center.x - r * 0.7f, center.y + r * 1.25f); lineTo(center.x + r * 0.1f, center.y + r * 0.9f); close() }
    drawPath(tail, color)
}

private fun DrawScope.drawStar(center: Offset, r: Float, color: Color) {
    val p = Path()
    for (i in 0 until 10) {
        val rad = if (i % 2 == 0) r else r * 0.45f
        val a = -PI / 2 + i * PI / 5
        val x = center.x + (rad * cos(a)).toFloat(); val y = center.y + (rad * sin(a)).toFloat()
        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close(); drawPath(p, color)
}

private fun DrawScope.drawLabel(measurer: androidx.compose.ui.text.TextMeasurer, text: String, center: Offset, size: androidx.compose.ui.unit.TextUnit, color: Color) {
    val layout = measurer.measure(text, TextStyle(fontSize = size, fontWeight = FontWeight.Bold, color = color))
    drawText(layout, topLeft = Offset(center.x - layout.size.width / 2f, center.y - layout.size.height / 2f))
}

/** Achievement medal with a numeric or symbolic glyph. */
@Composable
fun AchievementBadge(glyph: String, unlocked: Boolean, description: String, modifier: Modifier = Modifier, size: Dp = 56.dp) {
    val c = PolyglotTheme.colors
    val measurer = rememberTextMeasurer()
    Canvas(modifier.size(size).semantics { contentDescription = description }) {
        val w = this.size.width
        val fill = if (unlocked) c.accent else c.disabled
        drawCircle(fill.copy(alpha = 0.25f), w / 2)
        drawCircle(fill, w * 0.38f)
        drawCircle((if (unlocked) c.onAccent else c.onDisabled).copy(alpha = 0.35f), w * 0.38f, style = Stroke(w * 0.04f))
        drawLabel(measurer, glyph, Offset(w / 2, w / 2), (w * 0.3f).toSp(), if (unlocked) c.onAccent else c.onDisabled)
    }
}

