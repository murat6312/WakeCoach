package com.mehmetmetintekin.gorevlialarm.ui.edit

import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.text.format.DateFormat
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mehmetmetintekin.gorevlialarm.AppContainer
import com.mehmetmetintekin.gorevlialarm.R
import com.mehmetmetintekin.gorevlialarm.data.Alarm
import com.mehmetmetintekin.gorevlialarm.data.Difficulty
import com.mehmetmetintekin.gorevlialarm.data.MissionType
import com.mehmetmetintekin.gorevlialarm.data.SoundPack
import com.mehmetmetintekin.gorevlialarm.data.rawResId
import com.mehmetmetintekin.gorevlialarm.ui.WORKDAYS
import com.mehmetmetintekin.gorevlialarm.ui.difficultyName
import com.mehmetmetintekin.gorevlialarm.ui.durationText
import com.mehmetmetintekin.gorevlialarm.ui.missionName
import com.mehmetmetintekin.gorevlialarm.ui.parts.BigButton
import com.mehmetmetintekin.gorevlialarm.ui.parts.Choice
import com.mehmetmetintekin.gorevlialarm.ui.parts.ChoiceRow
import com.mehmetmetintekin.gorevlialarm.ui.parts.Group
import com.mehmetmetintekin.gorevlialarm.ui.parts.LinkRow
import com.mehmetmetintekin.gorevlialarm.ui.parts.PAGE_WIDTH
import com.mehmetmetintekin.gorevlialarm.ui.parts.Page
import com.mehmetmetintekin.gorevlialarm.ui.parts.StepperRow
import com.mehmetmetintekin.gorevlialarm.ui.parts.SwitchRow
import com.mehmetmetintekin.gorevlialarm.ui.parts.rememberNow
import com.mehmetmetintekin.gorevlialarm.ui.shortName
import com.mehmetmetintekin.gorevlialarm.ui.soundName
import com.mehmetmetintekin.gorevlialarm.ui.weekDays
import java.time.Duration
import java.time.ZonedDateTime
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** A new alarm ([alarmId] below zero) starts with the user's own defaults. */
@Composable
fun AlarmEditScreen(container: AppContainer, alarmId: Int, onDone: () -> Unit) {
    val context = LocalContext.current
    val stored = remember { container.alarmStore.get(alarmId) }
    val defaults by container.prefs.defaults.collectAsState(initial = null)
    val start = stored ?: defaults?.copy(id = container.alarmStore.nextId()) ?: return
    AlarmEditor(
        container = container,
        start = start,
        title = stringResource(if (stored == null) R.string.edit_title_new else R.string.edit_title_edit),
        withTime = true,
        onDelete = stored?.let { { container.delete(it); onDone() } },
        onSave = { alarm ->
            // A changed alarm is a promise again: it is on, and its day off is forgotten.
            val saved = container.engine.save(alarm.copy(enabled = true, skipDay = null, quick = false))
            saved.nextTriggerAt()?.let { at ->
                val left = (Duration.between(ZonedDateTime.now(), at).seconds + 59) / 60
                Toast.makeText(context, context.getString(R.string.rings_in, durationText(context, left)), Toast.LENGTH_LONG).show()
            }
            onDone()
        },
        onBack = onDone,
    )
}

/** The same choices without a time: what every new alarm starts with. */
@Composable
fun DefaultsScreen(container: AppContainer, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    val defaults by container.prefs.defaults.collectAsState(initial = null)
    AlarmEditor(
        container = container,
        start = defaults ?: return,
        title = stringResource(R.string.settings_defaults),
        withTime = false,
        onDelete = null,
        onSave = { alarm ->
            scope.launch {
                container.prefs.setDefaults(alarm)
                onDone()
            }
        },
        onBack = onDone,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AlarmEditor(
    container: AppContainer,
    start: Alarm,
    title: String,
    withTime: Boolean,
    onDelete: (() -> Unit)?,
    onSave: (Alarm) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    // Kept as it was when the page opened: saving changes the store underneath.
    val before = rememberSaveable(stateSaver = AlarmSaver) { mutableStateOf(start) }.value
    // Saveable draft: a rotation or process death must not silently discard edits.
    var draft by rememberSaveable(stateSaver = AlarmSaver) { mutableStateOf(start) }
    val time = rememberTimePickerState(before.hour, before.minute, DateFormat.is24HourFormat(context))
    val current = draft.copy(hour = time.hour, minute = time.minute)
    var asking by rememberSaveable { mutableStateOf(false) }
    val leave = { if (current != before) asking = true else onBack() }
    BackHandler(enabled = current != before) { asking = true }

    Page(
        title = title,
        onBack = leave,
        actions = {
            if (onDelete != null) {
                IconButton(onDelete) { Icon(painterResource(R.drawable.ic_delete), stringResource(R.string.delete_alarm)) }
            }
        },
        bottom = {
            BigButton(
                stringResource(R.string.save), { onSave(current) },
                Modifier.widthIn(max = PAGE_WIDTH).padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 14.dp),
            )
        },
    ) {
        if (withTime) {
            Surface(Modifier.fillMaxWidth(), MaterialTheme.shapes.large, MaterialTheme.colorScheme.surfaceContainer) {
                Column(Modifier.padding(top = 20.dp, bottom = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    TimePicker(time)
                    val now = rememberNow()
                    val at = current.copy(enabled = true, skipDay = null).armed(now).nextTriggerAt(now)
                    if (at != null) {
                        val left = (Duration.between(now, at).seconds + 59) / 60
                        Text(
                            stringResource(R.string.rings_in, durationText(context, left)), Modifier.padding(horizontal = 16.dp),
                            style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center,
                        )
                    }
                }
            }
            Days(draft.repeatDays) { draft = draft.copy(repeatDays = it) }
        }
        MissionChoice(draft) { draft = it }
        SoundChoice(container, draft) { draft = it }
        SnoozeChoice(draft) { draft = it }
        Group {
            SwitchRow(stringResource(R.string.wake_check), draft.wakeCheck, stringResource(R.string.wake_check_note), R.drawable.ic_eye) {
                draft = draft.copy(wakeCheck = it)
            }
        }
        if (withTime) {
            OutlinedTextField(
                value = draft.label,
                onValueChange = { draft = draft.copy(label = it.take(40)) },
                label = { Text(stringResource(R.string.label_hint)) },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    if (asking) {
        AlertDialog(
            onDismissRequest = { asking = false },
            title = { Text(stringResource(R.string.unsaved_title)) },
            text = { Text(stringResource(R.string.unsaved_text)) },
            confirmButton = { TextButton({ asking = false; onSave(current) }) { Text(stringResource(R.string.save)) } },
            dismissButton = { TextButton({ asking = false; onBack() }) { Text(stringResource(R.string.unsaved_drop)) } },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Days(chosen: Set<Int>, onChange: (Set<Int>) -> Unit) = Group(stringResource(R.string.days_section)) {
    ChoiceRow(
        listOf(emptySet(), WORKDAYS, (1..7).toSet()), chosen,
        {
            stringResource(
                when (it.size) {
                    0 -> R.string.one_time
                    7 -> R.string.every_day
                    else -> R.string.weekdays
                }
            )
        },
        onChoose = onChange,
    )
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
        maxItemsInEachRow = if (LocalDensity.current.fontScale > 1.3f) 4 else 7,
    ) {
        for (day in weekDays()) {
            val selected = day.value in chosen
            Choice(
                shortName(day), selected, Modifier.weight(1f).widthIn(min = 40.dp), Role.Checkbox, small = true,
                description = day.getDisplayName(TextStyle.FULL, Locale.getDefault()),
            ) { onChange(if (selected) chosen - day.value else chosen + day.value) }
        }
    }
}

@Composable
private fun MissionChoice(draft: Alarm, onChange: (Alarm) -> Unit) = Group(stringResource(R.string.mission_section)) {
    val choose = { mission: MissionType -> onChange(draft.copy(mission = mission)) }
    val group = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp).selectableGroup()
    if (LocalDensity.current.fontScale > 1.3f) {
        Column(group, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (mission in MissionType.entries) MissionCard(mission, draft.mission == mission, wide = true, Modifier.fillMaxWidth(), choose)
        }
    } else {
        Row(group, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (mission in MissionType.entries) MissionCard(mission, draft.mission == mission, wide = false, Modifier.weight(1f), choose)
        }
    }
    ChoiceRow(Difficulty.entries, draft.difficulty, { stringResource(difficultyName(it)) }) { onChange(draft.copy(difficulty = it)) }
    Text(
        stringArrayResource(missionNotes(draft.mission))[draft.difficulty.ordinal], Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun MissionCard(mission: MissionType, selected: Boolean, wide: Boolean, modifier: Modifier, onChoose: (MissionType) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val back by animateColorAsState(if (selected) colors.primary else colors.secondaryContainer, label = "mission")
    val front by animateColorAsState(if (selected) colors.onPrimary else colors.onSecondaryContainer, label = "mission")
    val card = modifier.clip(MaterialTheme.shapes.medium).background(back)
        .selectable(selected, role = Role.RadioButton) { onChoose(mission) }
        .padding(horizontal = if (wide) 18.dp else 4.dp, vertical = 14.dp)
    val picture = @Composable { Icon(painterResource(missionIcon(mission)), null, Modifier.size(30.dp), tint = front) }
    val name = @Composable { Text(stringResource(missionName(mission)), color = front, style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false) }
    if (wide) {
        Row(card, Arrangement.spacedBy(14.dp), Alignment.CenterVertically) { picture(); name() }
    } else {
        Column(card, horizontalAlignment = Alignment.CenterHorizontally) { picture(); name() }
    }
}

private fun missionIcon(mission: MissionType) = when (mission) {
    MissionType.MATH -> R.drawable.ic_math
    MissionType.MEMORY -> R.drawable.ic_memory
    MissionType.TYPING -> R.drawable.ic_typing
}

private fun missionNotes(mission: MissionType) = when (mission) {
    MissionType.MATH -> R.array.math_notes
    MissionType.MEMORY -> R.array.memory_notes
    MissionType.TYPING -> R.array.typing_notes
}

@Composable
private fun SoundChoice(container: AppContainer, draft: Alarm, onChange: (Alarm) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val preview = rememberSoundPreview()
    // The copy may take a moment; the page can have changed by then.
    val latest by rememberUpdatedState(draft)
    val change by rememberUpdatedState(onChange)

    fun take(uri: Uri?) {
        if (uri == null) return
        scope.launch {
            val sound = withContext(Dispatchers.IO) { container.sounds.copy(uri) }
            if (sound != null) change(latest.copy(customSound = sound))
            else Toast.makeText(context, R.string.sound_unreadable, Toast.LENGTH_LONG).show()
        }
    }

    val melody = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        @Suppress("DEPRECATION")
        take(result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI))
    }
    val file = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument(), ::take)
    fun launch(open: () -> Unit) {
        preview.stop()
        runCatching(open).onFailure { Toast.makeText(context, R.string.sound_unreadable, Toast.LENGTH_LONG).show() }
    }

    // Too large for a cloud backup, so on a new phone the copy may be missing.
    val own = remember(draft.customSound) { draft.customSound?.takeIf { container.sounds.file(it).exists() } }
    Group(stringResource(R.string.sound_section)) {
        for (pack in SoundPack.entries.reversed()) {
            SoundRow(
                stringResource(soundName(pack)), selected = own == null && draft.soundPack == pack, playing = preview.playing == pack,
                onChoose = { onChange(draft.copy(soundPack = pack, customSound = null)) },
                onPlay = { preview.toggle(pack, Uri.parse("android.resource://${context.packageName}/${pack.rawResId()}")) },
            )
        }
        own?.let { sound ->
            SoundRow(
                sound.title.ifBlank { stringResource(R.string.sound_own) }, selected = true, playing = preview.playing == sound, onChoose = {},
                onPlay = { preview.toggle(sound, Uri.fromFile(container.sounds.file(sound))) },
            )
        }
        val pickTitle = stringResource(R.string.sound_phone)
        LinkRow(R.drawable.ic_music, pickTitle) {
            launch {
                melody.launch(
                    Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, false)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, pickTitle)
                )
            }
        }
        LinkRow(R.drawable.ic_file, stringResource(R.string.sound_file)) { launch { file.launch(arrayOf("audio/*", "application/ogg")) } }
        HorizontalDivider(Modifier.padding(horizontal = 18.dp, vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
        SwitchRow(stringResource(R.string.max_volume), draft.maxVolume, stringResource(R.string.max_volume_note), R.drawable.ic_volume) {
            onChange(draft.copy(maxVolume = it))
        }
        SwitchRow(stringResource(R.string.gradual), draft.gradual, stringResource(R.string.gradual_note), R.drawable.ic_trend) {
            onChange(draft.copy(gradual = it))
        }
        SwitchRow(stringResource(R.string.vibrate), draft.vibrate, icon = R.drawable.ic_vibrate) { onChange(draft.copy(vibrate = it)) }
    }
}

@Composable
private fun SoundRow(name: String, selected: Boolean, playing: Boolean, onChoose: () -> Unit, onPlay: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).selectable(selected, role = Role.RadioButton, onClick = onChoose)
                .heightIn(min = 52.dp).padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected, onClick = null)
            Text(name, Modifier.padding(start = 16.dp), style = MaterialTheme.typography.bodyLarge)
        }
        IconButton(onPlay) {
            Icon(
                painterResource(if (playing) R.drawable.ic_stop else R.drawable.ic_play),
                stringResource(if (playing) R.string.preview_stop else R.string.preview_sound_of, name),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun SnoozeChoice(draft: Alarm, onChange: (Alarm) -> Unit) = Group(stringResource(R.string.snooze_section)) {
    SwitchRow(stringResource(R.string.allow_snooze), draft.snoozeEnabled, icon = R.drawable.ic_snooze) { onChange(draft.copy(snoozeEnabled = it)) }
    AnimatedVisibility(draft.snoozeEnabled) {
        Column {
            val length = draft.snoozeMinutes
            StepperRow(
                stringResource(R.string.snooze_length), stringResource(R.string.span_minutes, length),
                onLess = { onChange(draft.copy(snoozeMinutes = length - 1)) }.takeIf { length > 1 },
                onMore = { onChange(draft.copy(snoozeMinutes = length + 1)) }.takeIf { length < 15 },
            )
            // 1 … 5, then no limit at all (0).
            val limit = draft.snoozeLimit
            StepperRow(
                stringResource(R.string.snooze_count),
                if (limit == 0) stringResource(R.string.snooze_unlimited) else pluralStringResource(R.plurals.times, limit, limit),
                onLess = { onChange(draft.copy(snoozeLimit = if (limit == 0) 5 else limit - 1)) }.takeIf { limit != 1 },
                onMore = { onChange(draft.copy(snoozeLimit = if (limit == 5) 0 else limit + 1)) }.takeIf { limit != 0 },
            )
        }
    }
}

private val AlarmSaver = Saver<Alarm, String>(
    save = { Json.encodeToString(it) },
    restore = { Json.decodeFromString<Alarm>(it) },
)
