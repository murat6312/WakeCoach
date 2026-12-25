package com.mehmetmetintekin.gorevlialarm.ui.reliability

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mehmetmetintekin.gorevlialarm.AppContainer
import com.mehmetmetintekin.gorevlialarm.R
import com.mehmetmetintekin.gorevlialarm.reliability.CheckId
import com.mehmetmetintekin.gorevlialarm.reliability.ReliabilityChecker
import com.mehmetmetintekin.gorevlialarm.scheduling.Outcome
import com.mehmetmetintekin.gorevlialarm.scheduling.RingRecord
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** "Will it ring?": the settings that matter, this brand's steps and what really happened. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReliabilityScreen(container: AppContainer, onBack: () -> Unit) {
    val context = LocalContext.current
    val checker = remember { ReliabilityChecker(context.applicationContext) }
    val alarms by container.alarmStore.alarms.collectAsState()
    val history by container.engine.history.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.reliability_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            ReliabilityChecks(rememberChecks(checker, alarms), checker::openSettings)
            checker.brand?.let { brand ->
                Spacer(Modifier.height(8.dp))
                BrandGuide(brand) { checker.openSettings(CheckId.PHONE_BRAND) }
            }
            Spacer(Modifier.height(24.dp))
            History(history)
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun History(records: List<RingRecord>) {
    val context = LocalContext.current
    Text(
        text = stringResource(R.string.history_title),
        style = MaterialTheme.typography.titleMedium,
    )
    Spacer(Modifier.height(4.dp))
    if (records.isEmpty()) {
        Text(
            text = stringResource(R.string.history_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    Text(
        text = stringResource(R.string.history_summary, records.count { it.onTime }, records.size),
        style = MaterialTheme.typography.bodyLarge,
    )
    Spacer(Modifier.height(8.dp))
    records.forEach { record ->
        Text(
            text = historyLine(context, record),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(vertical = 4.dp),
        )
    }
    Spacer(Modifier.height(8.dp))
    OutlinedButton(onClick = { shareHistory(context, records) }) {
        Text(stringResource(R.string.history_share))
    }
}

private fun historyLine(context: Context, record: RingRecord): String {
    val planned = Instant.ofEpochMilli(record.plannedAt).atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT))
    val rang = when {
        record.rangAt == null -> return "$planned: " + context.getString(R.string.history_silent)
        record.onTime -> context.getString(R.string.history_on_time)
        else -> context.getString(
            R.string.history_late,
            ((record.rangAt - record.plannedAt) / 60_000L).toInt(),
        )
    }
    val ending = when (record.outcome) {
        Outcome.SOLVED -> R.string.history_solved
        Outcome.SNOOZED -> R.string.history_snoozed
        Outcome.EMERGENCY_STOPPED -> R.string.history_emergency
        Outcome.TIMED_OUT, Outcome.MISSED -> R.string.history_timed_out
        Outcome.REPLACED -> R.string.history_replaced
    }
    return "$planned: $rang, " + context.getString(ending)
}

/** Only the user can send this: it opens the share sheet with the text, nothing else leaves. */
private fun shareHistory(context: Context, records: List<RingRecord>) {
    val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName
    val text = (
        listOf("WakeCoach $version, ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}") +
            records.map { historyLine(context, it) }
        ).joinToString("\n")
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    context.startActivity(Intent.createChooser(send, null))
}
