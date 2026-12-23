package com.polyglot.academy.ui.app

import com.polyglot.academy.ui.designsystem.PolyIcons
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.platform.testTag
import com.polyglot.academy.ui.designsystem.LocalWidthClass
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.polyglot.academy.ui.designsystem.ContentColumn
import com.polyglot.academy.ui.designsystem.HeroIllustration
import com.polyglot.academy.ui.designsystem.HeroKind
import com.polyglot.academy.ui.designsystem.LoadingPlaceholder
import com.polyglot.academy.ui.designsystem.PolyglotTheme
import com.polyglot.academy.ui.designsystem.ScreenScaffold
import com.polyglot.academy.ui.designsystem.StateMessage
import com.polyglot.academy.ui.designsystem.scaffoldPadding
import com.polyglot.academy.ui.i18n.K
import com.polyglot.academy.ui.i18n.LocalStrings
import com.polyglot.academy.ui.navigation.Tab
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Renders the loading, error and ready states of a [Loader] consistently. */
@Composable
fun <T> LoadContent(loader: Loader<T>, modifier: Modifier = Modifier, content: @Composable (T) -> Unit) {
    val s = LocalStrings.current
    when (val st = loader.state) {
        Load.Loading -> ContentColumn(modifier.padding(top = 16.dp)) { LoadingPlaceholder(s[K.LOADING]) }
        is Load.Failed -> ContentColumn(modifier) {
            StateMessage(s[K.ERROR_TITLE], s[K.ERROR_BODY], illustration = { HeroIllustration(HeroKind.ERROR, s[K.ILLUSTRATION], size = 120.dp) },
                action = s[K.RETRY], onAction = loader::reload)
        }
        is Load.Ready -> content(st.value)
    }
}

/**
 * Standard scrolling screen: top bar with back, constrained content width, bottom spacing.
 * The page ends where the keyboard starts, so the field being typed in is never behind it.
 * A tab's main screen carries the navigation: a bottom bar on phones, a side rail on wider windows.
 * [wide] lets a screen that lays out [com.polyglot.academy.ui.designsystem.TwoPane]s use the extra width.
 */
@Composable
fun ScrollScreen(
    title: String,
    showBack: Boolean = true,
    tab: Tab? = null,
    wide: Boolean = false,
    actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {},
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    val app = LocalApp.current
    val s = LocalStrings.current
    val rail = tab != null && LocalWidthClass.current.hasRail
    Row(Modifier.fillMaxSize()) {
        if (rail) AppNavRail(tab!!)
        ScreenScaffold(
            title = title, onBack = if (showBack) ({ app.nav.pop() }) else null, backLabel = s[K.BACK], actions = actions,
            bottomBar = { if (tab != null && !rail) AppBottomBar(tab) },
            modifier = Modifier.weight(1f),
        ) { padding ->
            Column(Modifier.fillMaxSize().scaffoldPadding(padding).verticalScroll(rememberScrollState())) {
                ContentColumn(padding = PaddingValues(top = 4.dp, bottom = 24.dp), wide = wide, content = content)
            }
        }
    }
}

/** Each tab with its filled icon for the current tab and its outlined one for the others (ART-12). */
private val tabs = listOf(
    Triple(Tab.HOME, PolyIcons.Home to PolyIcons.HomeOutlined, K.NAV_HOME),
    Triple(Tab.LEARN, PolyIcons.School to PolyIcons.SchoolOutlined, K.NAV_LEARN),
    Triple(Tab.PRACTICE, PolyIcons.FitnessCenter to PolyIcons.FitnessCenterOutlined, K.NAV_PRACTICE),
    Triple(Tab.TUTORS, PolyIcons.RecordVoiceOver to PolyIcons.RecordVoiceOverOutlined, K.NAV_TUTORS),
    Triple(Tab.ME, PolyIcons.Person to PolyIcons.PersonOutlined, K.NAV_ME),
)

/** The same five tabs as [AppBottomBar], down the side of a tablet or desktop window (on the right in Arabic). */
@Composable
fun AppNavRail(current: Tab) {
    val app = LocalApp.current
    val s = LocalStrings.current
    val c = PolyglotTheme.colors
    NavigationRail(Modifier.fillMaxHeight().testTag("nav-rail"), containerColor = c.surface) {
        Spacer(Modifier.weight(1f))
        tabs.forEach { (tab, icons, key) ->
            NavigationRailItem(
                selected = tab == current, onClick = { if (tab != current) app.nav.switchTab(tab) },
                icon = { Icon(if (tab == current) icons.first else icons.second, contentDescription = null) },
                label = { Text(s[key], maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center) },
                modifier = Modifier.padding(vertical = 4.dp).testTag("tab-${tab.name.lowercase()}"),
                colors = NavigationRailItemDefaults.colors(selectedIconColor = c.onPrimaryContainer, selectedTextColor = c.textPrimary, indicatorColor = c.primaryContainer),
            )
        }
        Spacer(Modifier.weight(1f))
    }
}

@Composable
fun AppBottomBar(current: Tab) {
    val app = LocalApp.current
    val s = LocalStrings.current
    val c = PolyglotTheme.colors
    // Every tab keeps its name at any text size. Five names share a fixed width, so only their growth is
    // capped here; the rest of the app still follows the system text size in full.
    val density = androidx.compose.ui.platform.LocalDensity.current
    val labelDensity = androidx.compose.ui.unit.Density(density.density, minOf(density.fontScale, 1.3f))
    NavigationBar(Modifier.testTag("nav-bar"), containerColor = c.surface) {
        tabs.forEach { (tab, icons, key) ->
            NavigationBarItem(
                selected = tab == current, onClick = { if (tab != current) app.nav.switchTab(tab) },
                icon = { Icon(if (tab == current) icons.first else icons.second, contentDescription = null) },
                label = {
                    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides labelDensity) {
                        Text(s[key], maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    }
                },
                // The benchmark (ENG-19) finds the tabs by this tag, whatever the interface language.
                modifier = Modifier.testTag("tab-${tab.name.lowercase()}"),
                colors = NavigationBarItemDefaults.colors(selectedIconColor = c.onPrimaryContainer, selectedTextColor = c.textPrimary, indicatorColor = c.primaryContainer),
            )
        }
    }
}

/** This language has nothing for this screen yet: say so, and point to the lessons. */
@Composable
fun NoMaterialYet() {
    val app = LocalApp.current
    val s = LocalStrings.current
    StateMessage(s[K.NOT_ENOUGH_DATA], s[K.EMPTY_NO_MATERIAL_BODY], action = s[K.EMPTY_GO_TO_LESSONS], onAction = { app.nav.switchTab(Tab.LEARN) })
}

/** A screen whose item is gone (a deleted material, an old link): say so, with a way back. */
@Composable
fun NotFound(body: String) {
    val app = LocalApp.current
    val s = LocalStrings.current
    StateMessage(s[K.ERROR_TITLE], body, illustration = { HeroIllustration(HeroKind.ERROR, s[K.ILLUSTRATION], size = 120.dp) },
        action = s[K.BACK], onAction = { app.nav.pop() })
}

/** Shows a snackbar from any screen. */
fun AppScope.toast(scope: CoroutineScope, message: String) {
    scope.launch { snackbar.showSnackbar(message) }
}

@Composable
fun rememberToast(): (String) -> Unit {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    return { msg -> app.toast(scope, msg) }
}

@Composable
fun VSpace(h: Int) = Spacer(Modifier.height(h.dp))

