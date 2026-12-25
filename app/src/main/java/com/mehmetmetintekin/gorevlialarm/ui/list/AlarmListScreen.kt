package com.mehmetmetintekin.gorevlialarm.ui.list

import android.text.format.DateFormat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.mehmetmetintekin.gorevlialarm.AppContainer
import com.mehmetmetintekin.gorevlialarm.R
import com.mehmetmetintekin.gorevlialarm.data.Alarm
import com.mehmetmetintekin.gorevlialarm.reliability.CheckStatus
import com.mehmetmetintekin.gorevlialarm.reliability.ReliabilityCheck
import com.mehmetmetintekin.gorevlialarm.reliability.ReliabilityChecker
import com.mehmetmetintekin.gorevlialarm.reliability.bannerCheck
import com.mehmetmetintekin.gorevlialarm.ui.checkLabel
import com.mehmetmetintekin.gorevlialarm.ui.reliability.rememberChecks
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlarmListScreen(
    container: AppContainer,
    onAddAlarm: () -> Unit,
    onEditAlarm: (Int) -> Unit,
    onOpenReliability: () -> Unit,
) {
    val saved by container.alarmStore.alarms.collectAsState()
    val alarms = saved.sortedWith(compareBy({ it.hour }, { it.minute }, { it.id }))
    val context = LocalContext.current
    val checker = remember { ReliabilityChecker(context.applicationContext) }
    val banner = bannerCheck(rememberChecks(checker, alarms), alarms)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    TextButton(onClick = onOpenReliability) {
                        Text(stringResource(R.string.reliability_title))
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddAlarm) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.add_alarm))
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
        ) {
            if (banner != null) {
                ReliabilityBanner(banner, onFix = onOpenReliability)
                Spacer(Modifier.height(12.dp))
            }
            if (alarms.isEmpty()) {
                Spacer(Modifier.height(48.dp))
                Text(
                    text = stringResource(R.string.no_alarms_hint),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(alarms, key = { it.id }) { alarm ->
                        AlarmRow(
                            alarm = alarm,
                            onClick = { onEditAlarm(alarm.id) },
                            onToggle = { enabled -> container.engine.setEnabled(alarm.id, enabled) },
                            onDelete = { container.engine.delete(alarm.id) },
                        )
                    }
                    item { Spacer(Modifier.height(80.dp)) } // clear the FAB
                }
            }
        }
    }
}

/** Red only for what really stops an alarm; a phone set to silence gets a calmer colour. */
@Composable
private fun ReliabilityBanner(check: ReliabilityCheck, onFix: () -> Unit) {
    val blocking = check.status == CheckStatus.BLOCKING
    val colors = MaterialTheme.colorScheme
    val content = if (blocking) colors.onErrorContainer else colors.onTertiaryContainer
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (blocking) colors.errorContainer else colors.tertiaryContainer,
            contentColor = content,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Default.Warning, contentDescription = null)
            Spacer(Modifier.width(10.dp))
            Text(
                text = stringResource(
                    if (blocking) R.string.reliability_banner else checkLabel(check)
                ),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = onFix,
                colors = ButtonDefaults.textButtonColors(contentColor = content),
            ) {
                Text(stringResource(R.string.reliability_fix))
            }
        }
    }
}

@Composable
private fun AlarmRow(
    alarm: Alarm,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    Card(modifier = Modifier
        .fillMaxWidth()
        .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = timeDisplay(alarm),
                    style = MaterialTheme.typography.displaySmall,
                    color = if (alarm.enabled) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                    },
                )
                Text(
                    text = listOfNotNull(
                        alarm.label.takeIf { it.isNotBlank() },
                        daysSummary(alarm),
                        stringResource(missionLabel(alarm)),
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = stringResource(R.string.delete_alarm_of, timeDisplay(alarm)),
                )
            }
            val switchName = stringResource(R.string.alarm_switch, timeDisplay(alarm))
            Switch(
                checked = alarm.enabled,
                onCheckedChange = onToggle,
                modifier = Modifier.semantics { contentDescription = switchName },
            )
        }
    }
}

@Composable
private fun timeDisplay(alarm: Alarm): String {
    val context = LocalContext.current
    return if (DateFormat.is24HourFormat(context)) {
        alarm.timeText()
    } else {
        LocalTime.of(alarm.hour, alarm.minute)
            .format(DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()))
    }
}

@Composable
private fun daysSummary(alarm: Alarm): String {
    if (alarm.repeatDays.isEmpty()) return stringResource(R.string.one_time)
    if (alarm.repeatDays.size == 7) return stringResource(R.string.every_day)
    val locale = Locale.getDefault()
    return alarm.repeatDays.sorted().joinToString(" ") { value ->
        DayOfWeek.of(value).getDisplayName(TextStyle.SHORT, locale)
    }
}

private fun missionLabel(alarm: Alarm): Int = when (alarm.mission) {
    com.mehmetmetintekin.gorevlialarm.data.MissionType.MATH -> R.string.mission_math
    com.mehmetmetintekin.gorevlialarm.data.MissionType.MEMORY -> R.string.mission_memory
    com.mehmetmetintekin.gorevlialarm.data.MissionType.TYPING -> R.string.mission_typing
}
