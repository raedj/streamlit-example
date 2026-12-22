package com.polyglot.academy.ui.designsystem

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.InfiniteRepeatableSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Semantic colour tokens. Screens use these names, never raw hex values, so light/dark themes and
 * high-contrast mode stay consistent. Contrast pairs are verified in ContrastTest.
 */
@Immutable
data class PolyglotColors(
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondary: Color,
    val onSecondary: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val accent: Color,
    val onAccent: Color,
    val accentContainer: Color,
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val card: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val border: Color,
    val divider: Color,
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val error: Color,
    val errorContainer: Color,
    val info: Color,
    val infoContainer: Color,
    val disabled: Color,
    val onDisabled: Color,
    val focus: Color,
    val selection: Color,
    val progressTrack: Color,
    val onSuccess: Color,
    val onWarning: Color,
    val onError: Color,
    val onInfo: Color,
    val iconTint: Color,
    val iconTintMuted: Color,
    val borderStrong: Color,
    val scrim: Color,
    val chartSeries: List<Color>,
    val isDark: Boolean,
)

object PolyglotPalettes {
    private fun c(v: Long) = Color(v)
    fun fromSpec(p: PaletteSpec) = PolyglotColors(
        primary = c(p.primary),
        onPrimary = c(p.onPrimary),
        primaryContainer = c(p.primaryContainer),
        onPrimaryContainer = c(p.onPrimaryContainer),
        secondary = c(p.secondary),
        onSecondary = c(p.onSecondary),
        secondaryContainer = c(p.secondaryContainer),
        onSecondaryContainer = c(p.onSecondaryContainer),
        accent = c(p.accent),
        onAccent = c(p.onAccent),
        accentContainer = c(p.accentContainer),
        background = c(p.background),
        surface = c(p.surface),
        surfaceElevated = c(p.surfaceElevated),
        card = c(p.card),
        textPrimary = c(p.textPrimary),
        textSecondary = c(p.textSecondary),
        textMuted = c(p.textMuted),
        border = c(p.border),
        divider = c(p.divider),
        success = c(p.success),
        successContainer = c(p.successContainer),
        warning = c(p.warning),
        warningContainer = c(p.warningContainer),
        error = c(p.error),
        errorContainer = c(p.errorContainer),
        info = c(p.info),
        infoContainer = c(p.infoContainer),
        disabled = c(p.disabled),
        onDisabled = c(p.onDisabled),
        focus = c(p.focus),
        selection = c(p.selection),
        progressTrack = c(p.progressTrack),
        onSuccess = c(p.onSuccess),
        onWarning = c(p.onWarning),
        onError = c(p.onError),
        onInfo = c(p.onInfo),
        iconTint = c(p.iconTint),
        iconTintMuted = c(p.iconTintMuted),
        borderStrong = c(p.borderStrong),
        scrim = c(p.scrim),
        chartSeries = p.chartSeries.map(::c),
        isDark = p.isDark,
    )

    val Light = fromSpec(PaletteTokens.Light)
    val Dark = fromSpec(PaletteTokens.Dark)

    /** High-contrast variant: stronger text and borders, used when the learner enables it. */
    fun highContrast(base: PolyglotColors) = fromSpec(PaletteTokens.highContrast(if (base.isDark) PaletteTokens.Dark else PaletteTokens.Light))
}

@Immutable
data class Spacing(
    val xxs: Dp = 2.dp, val xs: Dp = 4.dp, val sm: Dp = 8.dp, val md: Dp = 12.dp, val lg: Dp = 16.dp,
    val xl: Dp = 24.dp, val xxl: Dp = 32.dp, val xxxl: Dp = 48.dp,
    /** Horizontal screen gutter. */
    val gutter: Dp = 16.dp,
    /** Minimum touch target (Material/Android accessibility guidance). */
    val touchTarget: Dp = 48.dp,
    /** Max content width on tablets/large windows so lines stay readable. */
    val maxContentWidth: Dp = 720.dp,
)

@Immutable
data class Radii(val sm: Dp = 8.dp, val md: Dp = 12.dp, val lg: Dp = 16.dp, val xl: Dp = 24.dp, val pill: Dp = 999.dp)

@Immutable
data class Elevations(val none: Dp = 0.dp, val low: Dp = 1.dp, val card: Dp = 2.dp, val raised: Dp = 6.dp)

/**
 * Named transition durations (MOT-02, 13-ANIMATION-SPECIFICATION section 1). Screens pick a token,
 * never a number, so the whole app speeds up, slows down or stops together.
 */
enum class MotionToken(val millis: Int) {
    /** Press feedback. */
    MICRO(100),
    /** Verdicts and moving between exercises; nothing that gates an answer may be slower. */
    SHORT(150),
    /** Screen changes. */
    MEDIUM(250),
    /** Charts, rings and the lesson summary. */
    LONG(400),
}

object MotionEasing {
    val Micro: Easing = FastOutLinearInEasing
    val Standard: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val EmphasizedDecelerate: Easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    fun of(token: MotionToken) = when (token) {
        MotionToken.MICRO -> Micro
        MotionToken.SHORT, MotionToken.MEDIUM -> Standard
        MotionToken.LONG -> EmphasizedDecelerate
    }
}

/** Periods of loops and step animations that are not transitions. Each one is off with reduced motion. */
object MotionLoops {
    const val SHIMMER = 900
    const val MIC_PULSE = 700
    const val AVATAR_TALK = 260
    const val AVATAR_LISTEN = 900
    const val AVATAR_DRIFT_IDLE = 4200
    const val AVATAR_DRIFT = 2400
    /** The thinking dots move one step at a time, 8 steps a second (NEW-06). */
    const val THINKING_STEP = 125
    const val MOUTH_OPEN = 60
    const val MOUTH_CLOSE = 180
    const val SHAKE_STEP = 45
    /** A wrong answer nudges the panel 6, 4 and 2 dp and stops, in 180 ms: a sign, not a punishment (MOT-12). */
    val SHAKE = listOf(6f, -4f, 2f, 0f)
}

/** Motion preferences resolved from settings and the device, with the specs built from the tokens. */
@Immutable
data class MotionPrefs(val reduced: Boolean) {
    fun duration(ms: Int) = if (reduced) 0 else ms
    fun duration(token: MotionToken) = if (reduced) 0 else token.millis

    /** A token's tween; a jump to the end when motion is reduced. */
    fun <T> tween(token: MotionToken): FiniteAnimationSpec<T> =
        if (reduced) snap() else androidx.compose.animation.core.tween(token.millis, easing = MotionEasing.of(token))

    /** Constant-speed playback, e.g. stroke-order demos, whose length depends on the content. */
    fun <T> linear(millis: Int): FiniteAnimationSpec<T> =
        if (reduced) snap() else androidx.compose.animation.core.tween(millis, easing = LinearEasing)

    /** Rings and badges settling into place (spring.gentle). */
    fun <T> gentleSpring(): FiniteAnimationSpec<T> = if (reduced) snap() else spring(dampingRatio = 0.8f, stiffness = 400f)

    /** The small pop of the answer feedback. */
    fun <T> bouncySpring(): FiniteAnimationSpec<T> = if (reduced) snap() else spring(dampingRatio = 0.45f, stiffness = 500f)

    /** A back-and-forth loop. Callers only start one when motion is not reduced. */
    fun <T> loop(periodMillis: Int, linear: Boolean = false, reverse: Boolean = true): InfiniteRepeatableSpec<T> =
        infiniteRepeatable(androidx.compose.animation.core.tween(periodMillis, easing = if (linear) LinearEasing else MotionEasing.Standard),
            if (reverse) RepeatMode.Reverse else RepeatMode.Restart)
}

val LocalPolyglotColors = staticCompositionLocalOf { PolyglotPalettes.Light }
val LocalSpacing = staticCompositionLocalOf { Spacing() }
val LocalRadii = staticCompositionLocalOf { Radii() }
val LocalElevations = staticCompositionLocalOf { Elevations() }
val LocalMotion = staticCompositionLocalOf { MotionPrefs(reduced = false) }

/** Tests count how often the moving parts recompose through this (MOT-03); always null in the app. */
internal val LocalMotionProbe = staticCompositionLocalOf<((String) -> Unit)?> { null }

/** Lets a test count recompositions of [name]; never skipped, so it runs every time its caller recomposes. */
@androidx.compose.runtime.Composable
@androidx.compose.runtime.NonRestartableComposable
internal fun MotionProbe(name: String) {
    LocalMotionProbe.current?.let { probe -> androidx.compose.runtime.SideEffect { probe(name) } }
}
