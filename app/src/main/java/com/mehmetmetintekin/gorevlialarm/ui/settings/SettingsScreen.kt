package com.mehmetmetintekin.gorevlialarm.ui.settings

import android.app.UiModeManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mehmetmetintekin.gorevlialarm.AppContainer
import com.mehmetmetintekin.gorevlialarm.R
import com.mehmetmetintekin.gorevlialarm.data.Evening
import com.mehmetmetintekin.gorevlialarm.data.ThemeChoice
import com.mehmetmetintekin.gorevlialarm.deviceLine
import com.mehmetmetintekin.gorevlialarm.reliability.CheckStatus
import com.mehmetmetintekin.gorevlialarm.reliability.ReliabilityChecker
import com.mehmetmetintekin.gorevlialarm.reportProblem
import com.mehmetmetintekin.gorevlialarm.ui.coach.Coach
import com.mehmetmetintekin.gorevlialarm.ui.coach.CoachMood
import com.mehmetmetintekin.gorevlialarm.ui.durationText
import com.mehmetmetintekin.gorevlialarm.ui.parts.ChoiceRow
import com.mehmetmetintekin.gorevlialarm.ui.parts.Group
import com.mehmetmetintekin.gorevlialarm.ui.parts.LinkRow
import com.mehmetmetintekin.gorevlialarm.ui.parts.Page
import com.mehmetmetintekin.gorevlialarm.ui.parts.StepperRow
import com.mehmetmetintekin.gorevlialarm.ui.parts.SwitchRow
import com.mehmetmetintekin.gorevlialarm.ui.parts.coachLookOnPage
import com.mehmetmetintekin.gorevlialarm.ui.reliability.rememberChecks
import java.util.Locale
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(container: AppContainer, onOpen: (String) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val theme by container.prefs.theme.collectAsState(initial = null)
    val evening by container.prefs.evening.collectAsState(initial = null)
    val alarms by container.alarmStore.alarms.collectAsState()
    val checker = remember { ReliabilityChecker(context.applicationContext) }
    val trouble = rememberChecks(checker, alarms).any { it.status == CheckStatus.BLOCKING || it.status == CheckStatus.WARNING }

    Page(stringResource(R.string.settings_title), onBack) {
        Group(stringResource(R.string.settings_alarms)) {
            LinkRow(
                if (trouble) R.drawable.ic_warning else R.drawable.ic_bell, stringResource(R.string.reliability_title),
                stringResource(if (trouble) R.string.settings_reliability_bad else R.string.settings_reliability_ok),
            ) { onOpen("reliability") }
            LinkRow(R.drawable.ic_play, stringResource(R.string.settings_trial), stringResource(R.string.settings_trial_note)) { onOpen("trial") }
            LinkRow(R.drawable.ic_tune, stringResource(R.string.settings_defaults), stringResource(R.string.settings_defaults_note)) { onOpen("defaults") }
        }
        evening?.let { now ->
            fun set(changed: Evening) { scope.launch { container.prefs.setEvening(changed) } }
            Group(stringResource(R.string.settings_evening)) {
                SwitchRow(stringResource(R.string.bedtime), now.reminder, stringResource(R.string.bedtime_note), R.drawable.ic_moon) { set(now.copy(reminder = it)) }
                AnimatedVisibility(now.reminder) {
                    StepperRow(
                        stringResource(R.string.bedtime_lead), durationText(context, now.lead.toLong()),
                        onLess = { set(now.copy(lead = now.lead - 30)) }.takeIf { now.lead > 6 * 60 },
                        onMore = { set(now.copy(lead = now.lead + 30)) }.takeIf { now.lead < 11 * 60 },
                    )
                }
                SwitchRow(stringResource(R.string.battery_warning), now.batteryWarning, stringResource(R.string.battery_warning_note), R.drawable.ic_battery) {
                    set(now.copy(batteryWarning = it))
                }
            }
        }
        Group(stringResource(R.string.settings_look)) {
            ChoiceRow(ThemeChoice.entries, theme, {
                stringResource(
                    when (it) {
                        ThemeChoice.SYSTEM -> R.string.theme_system
                        ThemeChoice.LIGHT -> R.string.theme_light
                        ThemeChoice.DARK -> R.string.theme_dark
                    }
                )
            }) {
                scope.launch { container.prefs.setTheme(it) }
                // So that the start screen the system draws before the app has the same colours.
                if (Build.VERSION.SDK_INT >= 31) {
                    context.getSystemService(UiModeManager::class.java).setApplicationNightMode(
                        when (it) {
                            ThemeChoice.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
                            ThemeChoice.LIGHT -> UiModeManager.MODE_NIGHT_NO
                            ThemeChoice.DARK -> UiModeManager.MODE_NIGHT_YES
                        }
                    )
                }
            }
            // Older versions have one language for the whole phone.
            if (Build.VERSION.SDK_INT >= 33) {
                LinkRow(R.drawable.ic_language, stringResource(R.string.settings_language), Locale.getDefault().let { it.getDisplayLanguage(it) }.replaceFirstChar(Char::titlecase)) {
                    val page = Uri.parse("package:${context.packageName}")
                    runCatching { context.startActivity(Intent(Settings.ACTION_APP_LOCALE_SETTINGS, page)) }
                        .onFailure { runCatching { context.startActivity(Intent(Settings.ACTION_LOCALE_SETTINGS)) } }
                }
            }
        }
        Group(stringResource(R.string.settings_help)) {
            LinkRow(R.drawable.ic_mail, stringResource(R.string.settings_report), stringResource(R.string.settings_report_note)) { reportProblem(context, container) }
            LinkRow(R.drawable.ic_privacy, stringResource(R.string.privacy_title)) { onOpen("privacy") }
            LinkRow(R.drawable.ic_terms, stringResource(R.string.terms_title)) { onOpen("terms") }
            LinkRow(R.drawable.ic_code, stringResource(R.string.licences_title)) { onOpen("licences") }
        }
        Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Coach(CoachMood.WAVING, coachLookOnPage(), Modifier.height(96.dp))
            Text(
                deviceLine(context).substringBefore(','), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
