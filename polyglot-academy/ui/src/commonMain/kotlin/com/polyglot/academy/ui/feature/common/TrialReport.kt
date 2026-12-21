package com.polyglot.academy.ui.feature.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.polyglot.academy.core.diagnostics.TrialNotes
import com.polyglot.academy.ui.app.LocalApp
import com.polyglot.academy.ui.designsystem.AppTextField
import com.polyglot.academy.ui.designsystem.PolyglotTheme
import com.polyglot.academy.ui.designsystem.QuietButton
import com.polyglot.academy.ui.i18n.K
import com.polyglot.academy.ui.i18n.LocalStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The trial edition's "There's a problem here" tab on the start edge (NEW-02). It saves a note with the current
 * screen, version and display setup to a file on the device; Settings copies the notes for sending.
 */
@Composable
fun TrialReportButton(widthDp: Dp, heightDp: Dp, modifier: Modifier = Modifier) {
    val app = LocalApp.current
    val s = LocalStrings.current
    val c = PolyglotTheme.colors
    var open by remember { mutableStateOf(false) }
    // Outside the dialog, so closing the dialog does not cancel the save.
    val scope = rememberCoroutineScope()
    val label = s[K.TRIAL_REPORT]
    Box(
        modifier.size(26.dp, 44.dp)
            .background(c.textSecondary.copy(alpha = 0.55f), RoundedCornerShape(topEnd = 12.dp, bottomEnd = 12.dp))
            .clickable { open = true }
            .semantics { contentDescription = label; role = Role.Button },
        contentAlignment = Alignment.Center,
    ) { Icon(Icons.Filled.Flag, null, tint = c.surface, modifier = Modifier.size(16.dp)) }
    if (!open) return

    val density = LocalDensity.current
    val screen = TrialNotes.Screen(
        route = app.nav.stack.joinToString(" > "),
        appVersion = app.platformUi.appVersion,
        platform = app.services.platform.platformName,
        interfaceLanguage = app.profile.interfaceLanguage.name.lowercase(),
        rtl = LocalLayoutDirection.current == LayoutDirection.Rtl,
        dark = c.isDark,
        systemFontScale = density.fontScale,
        largerText = app.settings.accessibility.largerText,
        highContrast = app.settings.accessibility.highContrast,
        reducedMotion = app.settings.accessibility.reducedMotion,
        widthDp = widthDp.value.toInt(), heightDp = heightDp.value.toInt(),
    )
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { open = false },
        title = { Text(label) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(s[K.TRIAL_REPORT_BODY], style = MaterialTheme.typography.bodySmall)
                AppTextField(note, { note = it }, s[K.TRIAL_REPORT_NOTE], singleLine = false, minLines = 3)
            }
        },
        confirmButton = {
            QuietButton(s[K.SAVE], {
                val text = note
                open = false
                scope.launch {
                    val count = withContext(Dispatchers.Default) {
                        val p = app.services.platform
                        val all = TrialNotes.append(p.trialNotes(), TrialNotes.entry(app.services.clock.nowMillis(), screen, text))
                        p.saveTrialNotes(all)
                        TrialNotes.count(all)
                    }
                    app.snackbar.showSnackbar(s.f(K.TRIAL_REPORT_SAVED, count))
                }
            }, enabled = note.isNotBlank())
        },
        dismissButton = { QuietButton(s[K.CANCEL], { open = false }) },
        containerColor = c.surface,
    )
}
