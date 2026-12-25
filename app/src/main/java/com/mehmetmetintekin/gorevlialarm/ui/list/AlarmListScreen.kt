package com.mehmetmetintekin.gorevlialarm.ui.list

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mehmetmetintekin.gorevlialarm.AppContainer
import com.mehmetmetintekin.gorevlialarm.R
import com.mehmetmetintekin.gorevlialarm.data.Alarm
import com.mehmetmetintekin.gorevlialarm.reliability.CheckStatus
import com.mehmetmetintekin.gorevlialarm.reliability.ReliabilityCheck
import com.mehmetmetintekin.gorevlialarm.reliability.ReliabilityChecker
import com.mehmetmetintekin.gorevlialarm.reliability.bannerCheck
import com.mehmetmetintekin.gorevlialarm.ring.RingActivity
import com.mehmetmetintekin.gorevlialarm.scheduling.Snooze
import com.mehmetmetintekin.gorevlialarm.ui.checkLabel
import com.mehmetmetintekin.gorevlialarm.ui.coach.Coach
import com.mehmetmetintekin.gorevlialarm.ui.coach.CoachLook
import com.mehmetmetintekin.gorevlialarm.ui.coach.CoachMood
import com.mehmetmetintekin.gorevlialarm.ui.dayText
import com.mehmetmetintekin.gorevlialarm.ui.daysText
import com.mehmetmetintekin.gorevlialarm.ui.durationText
import com.mehmetmetintekin.gorevlialarm.ui.missionName
import com.mehmetmetintekin.gorevlialarm.ui.parts.BigButton
import com.mehmetmetintekin.gorevlialarm.ui.parts.PAGE_WIDTH
import com.mehmetmetintekin.gorevlialarm.ui.parts.coachLookOnPage
import com.mehmetmetintekin.gorevlialarm.ui.parts.rememberNow
import com.mehmetmetintekin.gorevlialarm.ui.reliability.rememberChecks
import com.mehmetmetintekin.gorevlialarm.ui.theme.Palette
import com.mehmetmetintekin.gorevlialarm.ui.timeText
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Composable
fun AlarmListScreen(
    container: AppContainer,
    onAddAlarm: () -> Unit,
    onEditAlarm: (Int) -> Unit,
    onOpenReliability: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val engine = container.engine
    val saved by container.alarmStore.alarms.collectAsState()
    val snoozes by engine.snoozes.collectAsState()
    val alarms = saved.sortedWith(compareBy({ it.hour }, { it.minute }, { it.id }))
    val now = rememberNow()
    val checker = remember { ReliabilityChecker(context.applicationContext) }
    val banner = bannerCheck(rememberChecks(checker, alarms), alarms)
    val notices = remember { SnackbarHostState() }
    var choosingQuick by rememberSaveable { mutableStateOf(false) }

    fun tell(alarm: Alarm) {
        val at = alarm.nextTriggerAt() ?: return
        val text = context.getString(R.string.rings_in, durationText(context, minutesUntil(at)))
        scope.launch {
            notices.currentSnackbarData?.dismiss()
            notices.showSnackbar(text)
        }
    }

    // Deleted here or in the editor: either way it can be taken back.
    val deleted by container.justDeleted.collectAsState()
    LaunchedEffect(deleted) {
        val alarm = deleted ?: return@LaunchedEffect
        notices.currentSnackbarData?.dismiss()
        val answer = notices.showSnackbar(
            context.getString(R.string.alarm_deleted, timeText(context, alarm)),
            context.getString(R.string.undo), duration = SnackbarDuration.Long,
        )
        if (answer == SnackbarResult.ActionPerformed) engine.undelete(alarm)
        container.justDeleted.value = null
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.windowInsetsPadding(WindowInsets.safeDrawing), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = PAGE_WIDTH).fillMaxSize()) {
                LazyColumn(
                    Modifier.weight(1f),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item("title") {
                        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                stringResource(R.string.app_name), Modifier.weight(1f).semantics { heading() },
                                style = MaterialTheme.typography.headlineSmall,
                            )
                            IconButton(onOpenSettings) {
                                Icon(painterResource(R.drawable.ic_settings), stringResource(R.string.settings_title))
                            }
                        }
                    }
                    item("hero") { Hero(alarms, snoozes, now, onSkip = engine::skipNext) }
                    if (banner != null) item("banner") { ReliabilityBanner(banner, onOpenReliability, Modifier.animateItem()) }
                    items(alarms, key = { it.id }) { alarm ->
                        AlarmCard(
                            alarm, snoozes[alarm.id], now.toLocalDate(),
                            onClick = { onEditAlarm(alarm.id) },
                            onToggle = {
                                engine.setEnabled(alarm.id, it)
                                if (it) container.alarmStore.get(alarm.id)?.let(::tell)
                            },
                            onDelete = { container.delete(alarm) },
                            onUnskip = { engine.unskip(alarm.id) },
                            onSolveNow = { context.startActivity(RingActivity.upIntent(context, alarm.id)) },
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
                Row(
                    Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 14.dp, top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilledTonalIconButton({ choosingQuick = true }, Modifier.size(60.dp), shape = MaterialTheme.shapes.large) {
                        Icon(painterResource(R.drawable.ic_bolt), stringResource(R.string.quick_alarm), Modifier.size(28.dp))
                    }
                    BigButton(stringResource(R.string.add_alarm), onAddAlarm, Modifier.weight(1f))
                }
            }
            SnackbarHost(notices, Modifier.align(Alignment.BottomCenter).widthIn(max = PAGE_WIDTH).padding(bottom = 84.dp)) {
                Snackbar(it, shape = MaterialTheme.shapes.medium, actionColor = MaterialTheme.colorScheme.inversePrimary)
            }
        }
    }

    if (choosingQuick) {
        QuickSheet(
            onDismiss = { choosingQuick = false },
            onChoose = { minutes ->
                choosingQuick = false
                scope.launch {
                    val like = container.prefs.defaults.first().copy(label = context.getString(R.string.quick_alarm))
                    tell(engine.addQuick(minutes, like))
                }
            },
        )
    }
}

private fun minutesUntil(at: ZonedDateTime): Long = (Duration.between(ZonedDateTime.now(), at).seconds + 59) / 60

/** The night card: when the coach gets up, and how he feels about it. */
@Composable
private fun Hero(alarms: List<Alarm>, snoozes: Map<Int, Snooze>, now: ZonedDateTime, onSkip: (Int) -> Unit) {
    val context = LocalContext.current
    val next = alarms.filter { it.enabled }.mapNotNull { a -> a.nextTriggerAt(now)?.let { a to it } }.minByOrNull { it.second }
    val snooze = snoozes.values.minOfOrNull { it.until }
    Surface(Modifier.fillMaxWidth(), MaterialTheme.shapes.extraLarge, Palette.Night, Palette.Cream) {
        BoxWithConstraints {
            // Large text gets the whole width; the coach moves on top.
            val narrow = maxWidth < 300.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
            val mood = when {
                next != null || snooze != null -> CoachMood.SLEEPING
                alarms.isEmpty() -> CoachMood.WAVING
                else -> CoachMood.WORRIED
            }
            val words = @Composable { modifier: Modifier ->
                Column(modifier) {
                    when {
                        snooze != null && (next == null || snooze < next.second.toInstant().toEpochMilli()) -> {
                            Text(stringResource(R.string.hero_snoozed), style = MaterialTheme.typography.titleMedium)
                            Text(timeText(context, snooze), style = MaterialTheme.typography.displayMedium, maxLines = 1)
                        }
                        next != null -> {
                            val (alarm, at) = next
                            Text(dayText(context, at.toLocalDate(), now.toLocalDate()), style = MaterialTheme.typography.titleMedium)
                            Text(
                                timeText(context, alarm), maxLines = 1,
                                style = if (DateFormat.is24HourFormat(context)) MaterialTheme.typography.displayMedium else MaterialTheme.typography.displaySmall,
                            )
                            Text(
                                stringResource(R.string.hero_sleep, durationText(context, minutesUntil(at))),
                                style = MaterialTheme.typography.bodyLarge, color = Palette.Lavender,
                            )
                            if (alarm.isRepeating) {
                                TextButton(
                                    onClick = { onSkip(alarm.id) }, contentPadding = PaddingValues(0.dp),
                                    colors = ButtonDefaults.textButtonColors(contentColor = Palette.Sun),
                                ) {
                                    Icon(painterResource(R.drawable.ic_skip), null, Modifier.size(20.dp))
                                    Text(stringResource(R.string.skip_once), Modifier.padding(start = 6.dp), style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                        else -> {
                            val empty = alarms.isEmpty()
                            Text(stringResource(if (empty) R.string.hero_empty_title else R.string.hero_off_title), style = MaterialTheme.typography.headlineSmall)
                            Text(
                                stringResource(if (empty) R.string.hero_empty_text else R.string.hero_off_text),
                                Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyLarge, color = Palette.Lavender,
                            )
                        }
                    }
                }
            }
            if (narrow) {
                Column(Modifier.padding(20.dp)) {
                    Coach(mood, CoachLook.ON_NIGHT, Modifier.height(120.dp))
                    words(Modifier.fillMaxWidth())
                }
            } else {
                Row(Modifier.padding(start = 12.dp, end = 18.dp, top = 14.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Coach(mood, CoachLook.ON_NIGHT, Modifier.width(152.dp))
                    words(Modifier.weight(1f).padding(start = 10.dp))
                }
            }
        }
    }
}

/** Red only for what really stops an alarm; a phone set to silence gets a calmer colour. */
@Composable
private fun ReliabilityBanner(check: ReliabilityCheck, onFix: () -> Unit, modifier: Modifier) {
    val blocking = check.status == CheckStatus.BLOCKING
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onFix, modifier = modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
        color = if (blocking) colors.errorContainer else colors.tertiaryContainer,
        contentColor = if (blocking) colors.onErrorContainer else colors.onTertiaryContainer,
    ) {
        Row(Modifier.padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_warning), contentDescription = null)
            Text(
                stringResource(if (blocking) R.string.reliability_banner else checkLabel(check)),
                Modifier.weight(1f).padding(horizontal = 12.dp), style = MaterialTheme.typography.bodyLarge,
            )
            Text(stringResource(R.string.reliability_fix), style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun AlarmCard(
    alarm: Alarm,
    snooze: Snooze?,
    today: LocalDate,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
    onUnskip: () -> Unit,
    onSolveNow: () -> Unit,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val time = timeText(context, alarm)
    val colors = MaterialTheme.colorScheme
    val swipe = rememberSwipeToDismissBoxState(
        confirmValueChange = {
            if (it == SwipeToDismissBoxValue.EndToStart) onDelete()
            it == SwipeToDismissBoxValue.EndToStart
        },
    )
    // A card that came back with "undo" would remember that it had been swept aside.
    LaunchedEffect(Unit) { swipe.snapTo(SwipeToDismissBoxValue.Settled) }
    SwipeToDismissBox(
        state = swipe, enableDismissFromStartToEnd = false, modifier = modifier,
        backgroundContent = {
            Box(
                Modifier.fillMaxSize().clip(MaterialTheme.shapes.large).background(colors.errorContainer).padding(end = 24.dp),
                contentAlignment = Alignment.CenterEnd,
            ) { Icon(painterResource(R.drawable.ic_delete), null, tint = colors.onErrorContainer) }
        },
    ) {
        val deleteName = stringResource(R.string.delete_alarm)
        Surface(
            onClick = onClick, shape = MaterialTheme.shapes.large,
            color = if (alarm.enabled) colors.surfaceContainer else colors.surfaceDim,
            contentColor = if (alarm.enabled) colors.onSurface else colors.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().semantics {
                customActions = listOf(CustomAccessibilityAction(deleteName) { onDelete(); true })
            },
        ) {
            Column(Modifier.padding(start = 20.dp, end = 16.dp, top = 12.dp, bottom = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(time, style = MaterialTheme.typography.headlineLarge, maxLines = 1)
                        Text(
                            listOfNotNull(alarm.label.takeIf { it.isNotBlank() }, daysText(context, alarm)).joinToString(" · "),
                            style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant,
                        )
                    }
                    val large = LocalDensity.current.fontScale > 1.2f
                    if (!large) MissionChip(alarm)
                    val switchName = stringResource(R.string.alarm_switch, time)
                    Switch(alarm.enabled, onToggle, Modifier.padding(start = 14.dp).semantics { contentDescription = switchName })
                }
                if (snooze != null) {
                    Note(stringResource(R.string.snooze_title, timeText(context, snooze.until)), stringResource(R.string.snooze_solve_now), onSolveNow)
                }
                val skipped = alarm.skipDay?.takeIf { alarm.enabled && it >= today.toEpochDay() }
                if (skipped != null) {
                    Note(stringResource(R.string.skipped, dayText(context, LocalDate.ofEpochDay(skipped), today)), stringResource(R.string.undo), onUnskip)
                }
            }
        }
    }
}

@Composable
private fun MissionChip(alarm: Alarm) {
    Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.secondaryContainer) {
        Text(
            stringResource(missionName(alarm.mission)), Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

@Composable
private fun Note(text: String, action: String, onAction: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        TextButton(onAction) { Text(action, style = MaterialTheme.typography.labelMedium) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuickSheet(onDismiss: () -> Unit, onChoose: (Int) -> Unit) {
    ModalBottomSheet(onDismiss, containerColor = MaterialTheme.colorScheme.background) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Coach(CoachMood.WAVING, coachLookOnPage(), Modifier.height(96.dp))
                Column(Modifier.padding(start = 12.dp)) {
                    Text(stringResource(R.string.quick_title), style = MaterialTheme.typography.headlineSmall)
                    Text(
                        stringResource(R.string.quick_text), style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            for (row in listOf(listOf(10, 15, 20), listOf(30, 45, 60))) {
                Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    for (minutes in row) {
                        FilledTonalButton(
                            { onChoose(minutes) }, Modifier.weight(1f).heightIn(min = 64.dp),
                            shape = MaterialTheme.shapes.medium, contentPadding = PaddingValues(6.dp),
                        ) { Text(stringResource(R.string.span_minutes, minutes), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center) }
                    }
                }
            }
        }
    }
}
