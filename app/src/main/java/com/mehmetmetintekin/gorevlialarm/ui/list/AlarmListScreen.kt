package com.mehmetmetintekin.gorevlialarm.ui.list

import android.content.Intent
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
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.mehmetmetintekin.gorevlialarm.AppContainer
import com.mehmetmetintekin.gorevlialarm.R
import com.mehmetmetintekin.gorevlialarm.data.Alarm
import com.mehmetmetintekin.gorevlialarm.data.AlarmRepository
import com.mehmetmetintekin.gorevlialarm.reliability.CheckStatus
import com.mehmetmetintekin.gorevlialarm.reliability.ReliabilityCheck
import com.mehmetmetintekin.gorevlialarm.reliability.ReliabilityChecker
import com.mehmetmetintekin.gorevlialarm.scheduling.AlarmScheduler
import com.mehmetmetintekin.gorevlialarm.ui.checkLabel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

class AlarmListViewModel(
    private val repository: AlarmRepository,
    private val scheduler: AlarmScheduler,
) : ViewModel() {

    val alarms = repository.alarms
        .map { list -> list.sortedWith(compareBy({ it.hour }, { it.minute }, { it.id })) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setEnabled(alarm: Alarm, enabled: Boolean) {
        viewModelScope.launch {
            repository.setEnabled(alarm.id, enabled)
            scheduler.schedule(alarm.copy(enabled = enabled))
        }
    }

    fun delete(alarm: Alarm) {
        viewModelScope.launch {
            repository.delete(alarm.id)
            scheduler.cancel(alarm.id)
        }
    }

    companion object {
        fun factory(container: AppContainer) = viewModelFactory {
            initializer { AlarmListViewModel(container.alarmRepository, container.alarmScheduler) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlarmListScreen(
    container: AppContainer,
    onAddAlarm: () -> Unit,
    onEditAlarm: (Int) -> Unit,
    viewModel: AlarmListViewModel = viewModel(factory = AlarmListViewModel.factory(container)),
) {
    val alarms by viewModel.alarms.collectAsState()
    val context = LocalContext.current
    val checker = remember { ReliabilityChecker(context.applicationContext) }
    var checks by remember { mutableStateOf(checker.runChecks()) }
    var showChecksDialog by remember { mutableStateOf(false) }

    // Re-run reliability checks whenever the user returns from a settings screen.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) checks = checker.runChecks()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.app_name)) }) },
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
            if (checks.any { it.status == CheckStatus.ACTION_NEEDED }) {
                ReliabilityBanner(onFix = { showChecksDialog = true })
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
                            onToggle = { enabled -> viewModel.setEnabled(alarm, enabled) },
                            onDelete = { viewModel.delete(alarm) },
                        )
                    }
                    item { Spacer(Modifier.height(80.dp)) } // clear the FAB
                }
            }
        }
    }

    if (showChecksDialog) {
        ReliabilityDialog(
            checks = checks,
            onOpenSetting = { id ->
                runCatching {
                    context.startActivity(
                        checker.settingsIntent(id).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            },
            onDismiss = { showChecksDialog = false },
        )
    }
}

@Composable
private fun ReliabilityBanner(onFix: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Default.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = stringResource(R.string.reliability_banner),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onFix) {
                Text(stringResource(R.string.reliability_fix))
            }
        }
    }
}

@Composable
private fun ReliabilityDialog(
    checks: List<ReliabilityCheck>,
    onOpenSetting: (com.mehmetmetintekin.gorevlialarm.reliability.CheckId) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.reliability_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                checks.forEach { check ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = (if (check.status == CheckStatus.OK) "✅ " else "⚠️ ") +
                                stringResource(checkLabel(check)),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        if (check.status != CheckStatus.OK) {
                            TextButton(onClick = { onOpenSetting(check.id) }) {
                                Text(stringResource(R.string.reliability_open))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
        },
    )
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
                    contentDescription = stringResource(R.string.delete_alarm),
                )
            }
            Switch(checked = alarm.enabled, onCheckedChange = onToggle)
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
