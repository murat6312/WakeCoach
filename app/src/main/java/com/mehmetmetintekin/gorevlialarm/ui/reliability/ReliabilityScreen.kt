package com.mehmetmetintekin.gorevlialarm.ui.reliability

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mehmetmetintekin.gorevlialarm.AppContainer
import com.mehmetmetintekin.gorevlialarm.R
import com.mehmetmetintekin.gorevlialarm.deviceLine
import com.mehmetmetintekin.gorevlialarm.reliability.CheckId
import com.mehmetmetintekin.gorevlialarm.reliability.CheckStatus
import com.mehmetmetintekin.gorevlialarm.reliability.ReliabilityChecker
import com.mehmetmetintekin.gorevlialarm.scheduling.Outcome
import com.mehmetmetintekin.gorevlialarm.scheduling.RingRecord
import com.mehmetmetintekin.gorevlialarm.ui.coach.Coach
import com.mehmetmetintekin.gorevlialarm.ui.coach.CoachMood
import com.mehmetmetintekin.gorevlialarm.ui.parts.Group
import com.mehmetmetintekin.gorevlialarm.ui.parts.Page
import com.mehmetmetintekin.gorevlialarm.ui.parts.QuietButton
import com.mehmetmetintekin.gorevlialarm.ui.parts.accented
import com.mehmetmetintekin.gorevlialarm.ui.parts.coachLookOnPage
import com.mehmetmetintekin.gorevlialarm.ui.theme.good
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** "Will it ring?": the settings that matter, this brand's steps and what really happened. */
@Composable
fun ReliabilityScreen(container: AppContainer, onBack: () -> Unit) {
    val context = LocalContext.current
    val checker = remember { ReliabilityChecker(context.applicationContext) }
    val alarms by container.alarmStore.alarms.collectAsState()
    val history by container.engine.history.collectAsState()
    val checks = rememberChecks(checker, alarms)
    val ready = checks.none { it.status == CheckStatus.BLOCKING || it.status == CheckStatus.WARNING }

    Page(stringResource(R.string.reliability_title), onBack) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Coach(if (ready) CoachMood.PROUD else CoachMood.WORRIED, coachLookOnPage(), Modifier.weight(.42f))
            Text(
                accented(stringResource(if (ready) R.string.checks_line_ready else R.string.checks_line), MaterialTheme.colorScheme.primary),
                Modifier.weight(.58f).padding(start = 12.dp), style = MaterialTheme.typography.headlineSmall,
            )
        }
        ReliabilityChecks(checks, checker::openSettings)
        checker.brand?.let { brand -> BrandGuide(brand) { checker.openSettings(CheckId.PHONE_BRAND) } }
        History(history)
    }
}

@Composable
private fun History(records: List<RingRecord>) = Group(stringResource(R.string.history_title)) {
    val context = LocalContext.current
    if (records.isEmpty()) {
        Text(stringResource(R.string.history_empty), Modifier.padding(horizontal = 18.dp, vertical = 8.dp), style = MaterialTheme.typography.bodyLarge)
        return@Group
    }
    Text(
        stringResource(R.string.history_summary, records.count { it.onTime }, records.size),
        Modifier.padding(horizontal = 18.dp, vertical = 8.dp), style = MaterialTheme.typography.titleMedium,
    )
    for (record in records) {
        Row(Modifier.padding(horizontal = 18.dp, vertical = 5.dp)) {
            Icon(
                painterResource(if (record.onTime) R.drawable.ic_check else R.drawable.ic_warning), null, Modifier.size(20.dp),
                tint = if (record.onTime) MaterialTheme.colorScheme.good else MaterialTheme.colorScheme.error,
            )
            Text(historyLine(context, record), Modifier.padding(start = 12.dp), style = MaterialTheme.typography.bodyMedium)
        }
    }
    QuietButton(stringResource(R.string.history_share), { shareHistory(context, records) }, Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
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
    val text = (
        listOf(deviceLine(context)) +
            records.map { historyLine(context, it) }
        ).joinToString("\n")
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    context.startActivity(Intent.createChooser(send, null))
}
