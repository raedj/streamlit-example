package com.polyglot.academy.ui.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.polyglot.academy.core.model.AppSettings
import com.polyglot.academy.core.model.LearnerProfile
import com.polyglot.academy.core.service.AppServices
import com.polyglot.academy.ui.designsystem.MotionToken
import com.polyglot.academy.ui.designsystem.PolyglotTheme
import com.polyglot.academy.ui.feature.onboarding.OnboardingFlow
import com.polyglot.academy.ui.i18n.LocalStrings
import com.polyglot.academy.ui.i18n.Localizer
import com.polyglot.academy.ui.navigation.Navigator
import com.polyglot.academy.ui.navigation.Route
import kotlinx.coroutines.flow.Flow

/** System back integration (Android back gesture); no-op on platforms without one. */
@Composable
expect fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit)

/**
 * System back with its gesture (MOT-15): [onBack] collects how far the finger has moved (0 to 1, or 0 to -1 when it
 * moves left, from the right edge). The flow ends
 * normally when the learner goes back and is cancelled when they change their mind. The back button gives an empty flow.
 */
@Composable
expect fun PlatformBackGesture(enabled: Boolean, onBack: suspend (progress: Flow<Float>) -> Unit)

/**
 * Root of the application UI. Profile and settings are observed from the database so every
 * change (language, theme, accessibility) applies immediately everywhere.
 */
@Composable
fun PolyglotApp(services: AppServices, platformUi: PlatformUi, initialStack: List<Route>? = null) {
    val profileState = services.store.profile.collectAsState(initial = null as LearnerProfile?)
    val settingsState = services.store.settings.collectAsState(initial = null as AppSettings?)
    val p = profileState.value; val st = settingsState.value
    val strings = remember(p?.interfaceLanguage) { Localizer(p?.interfaceLanguage ?: com.polyglot.academy.core.model.LanguageCode.ARABIC) }
    // The phone's setting is read again whenever the window gets the focus back, e.g. after its settings (MOT-04).
    val focused = androidx.compose.ui.platform.LocalWindowInfo.current.isWindowFocused
    val systemReduces = remember(platformUi, focused) { platformUi.systemReducesMotion() }
    val reduced = (st?.accessibility ?: com.polyglot.academy.core.model.AccessibilitySettings()).reducesMotion(systemReduces)
    com.polyglot.academy.ui.designsystem.MotionProbe(if (reduced) "reduced" else "full")
    PolyglotTheme(
        themeMode = st?.theme ?: com.polyglot.academy.core.model.ThemeMode.SYSTEM,
        rtl = strings.isRtl,
        highContrast = st?.accessibility?.highContrast == true,
        reducedMotion = reduced,
        textScale = if (st?.accessibility?.largerText == true) 1.15f else 1f,
    ) {
        val haptics = st?.accessibility?.hapticFeedback != false
        val sounds = st?.accessibility?.answerSounds != false
        val cues = remember(platformUi, haptics, sounds) { com.polyglot.academy.ui.designsystem.AnswerCues(haptics, sounds) { pcm, rate -> platformUi.playPcm(pcm, rate) } }
        CompositionLocalProvider(LocalStrings provides strings, com.polyglot.academy.ui.designsystem.LocalScriptFonts provides remember(platformUi) { com.polyglot.academy.ui.designsystem.ScriptFonts(urdu = platformUi.urduFont) },
            com.polyglot.academy.ui.designsystem.LocalAnswerCues provides cues,
            com.polyglot.academy.ui.designsystem.LocalBannerKindLabel provides remember(strings) { { kind -> strings[when (kind) {
                com.polyglot.academy.ui.designsystem.BannerKind.INFO -> com.polyglot.academy.ui.i18n.K.BANNER_INFO
                com.polyglot.academy.ui.designsystem.BannerKind.SUCCESS -> com.polyglot.academy.ui.i18n.K.BANNER_SUCCESS
                com.polyglot.academy.ui.designsystem.BannerKind.WARNING -> com.polyglot.academy.ui.i18n.K.BANNER_WARNING
                com.polyglot.academy.ui.designsystem.BannerKind.ERROR -> com.polyglot.academy.ui.i18n.K.BANNER_ERROR
            }] } }) {
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize().background(PolyglotTheme.colors.background)) {
              CompositionLocalProvider(com.polyglot.academy.ui.designsystem.LocalWidthClass provides com.polyglot.academy.ui.designsystem.WidthClass.of(maxWidth)) {
                if (p != null && st != null) {
                    val nav = rememberSaveable(saver = Navigator.saver) { Navigator(initialStack ?: listOf(Route.TabRoot(com.polyglot.academy.ui.navigation.Tab.HOME))) }
                    val snackbar = remember { SnackbarHostState() }
                    val scope = remember(services, nav, platformUi, snackbar) { AppScope(services, nav, platformUi, snackbar, profileState, settingsState) }
                    CompositionLocalProvider(LocalApp provides scope) {
                        if (!p.onboardingCompleted) OnboardingFlow() else MainShell(nav)
                        if (services.edition.trialTools) com.polyglot.academy.ui.feature.common.TrialReportButton(maxWidth, maxHeight, Modifier.align(Alignment.CenterStart))
                        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 80.dp))
                    }
                }
              }
            }
        }
    }
}

@Composable
private fun MainShell(nav: Navigator) {
    com.polyglot.academy.ui.designsystem.MotionProbe("shell")
    val platformUi = LocalApp.current.platformUi
    // A photo that came back after Android closed the app while the camera was open opens for import (ENG-12).
    androidx.compose.runtime.LaunchedEffect(platformUi) {
        platformUi.recoveredPhoto.collect { bytes ->
            if (bytes != null) {
                platformUi.clearRecoveredPhoto()
                com.polyglot.academy.ui.feature.me.PendingPhoto.bytes = bytes
                if (nav.stack.last() == Route.PhotoImport) nav.pop()
                nav.push(Route.PhotoImport)
            }
        }
    }
    val top = nav.stack.last()
    val screen = (top as? Route.TabRoot)?.tab?.name?.lowercase() ?: top::class.simpleName ?: "screen"
    androidx.compose.runtime.LaunchedEffect(screen) { platformUi.screenShown(screen) }
    val motion = PolyglotTheme.motion
    val reduced = motion.reduced
    val screens = remember(nav) { StackTransition(nav.stack.toList()) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    PlatformBackGesture(enabled = nav.handlesSystemBack) { progress ->
        screens.follow(progress, nav.backTarget, preview = !reduced, scope) { nav.systemBack() }
    }
    val stack = nav.stack.toList()
    androidx.compose.runtime.LaunchedEffect(screens, stack) { screens.show(stack) }
    val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    // The whole stack is the state, so the direction is known: deeper slides in from the reading side,
    // back slides the other way, and a tab switch only fades.
    val twoPanes = com.polyglot.academy.ui.designsystem.LocalWidthClass.current.twoPanes
    rememberTransition(screens.state, label = "route").AnimatedContent(
        // The settings list and its open page are one screen on a wide window (UX-16): no transition between them.
        contentKey = { it.last().let { r -> if (twoPanes && r is Route.SettingsPage) Route.Settings else r } },
        transitionSpec = {
            val depth = targetState.size.compareTo(initialState.size)
            val sign = depth * (if (rtl) -1 else 1)
            when {
                // The finger moves the leaving screen off the previous one, which waits underneath, slightly dimmed.
                screens.gesture -> ContentTransform(
                    fadeIn(motion.tween(MotionToken.MEDIUM), initialAlpha = 0.6f),
                    androidx.compose.animation.slideOutHorizontally(motion.tween(MotionToken.MEDIUM)) { if (screens.toTheRight) it else -it },
                    targetContentZIndex = -1f, sizeTransform = null,
                )
                reduced -> ContentTransform(fadeIn(motion.tween(MotionToken.SHORT)), fadeOut(motion.tween(MotionToken.SHORT)))
                depth == 0 -> fadeIn(motion.tween(MotionToken.SHORT)) togetherWith fadeOut(motion.tween(MotionToken.MICRO))
                else -> (fadeIn(motion.tween(MotionToken.SHORT)) + slideInHorizontally(motion.tween(MotionToken.MEDIUM)) { sign * it / 12 }) togetherWith
                    (fadeOut(motion.tween(MotionToken.MICRO)) + androidx.compose.animation.slideOutHorizontally(motion.tween(MotionToken.MEDIUM)) { -sign * it / 24 })
            }
        },
    ) { shown -> RouteContent(shown.last()) }
}
