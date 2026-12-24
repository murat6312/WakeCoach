package com.mehmetmetintekin.gorevlialarm.ui.edit

import android.content.Context
import android.media.MediaPlayer
import android.text.format.DateFormat
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.mehmetmetintekin.gorevlialarm.AppContainer
import com.mehmetmetintekin.gorevlialarm.R
import com.mehmetmetintekin.gorevlialarm.data.Alarm
import com.mehmetmetintekin.gorevlialarm.data.AlarmRepository
import com.mehmetmetintekin.gorevlialarm.data.Difficulty
import com.mehmetmetintekin.gorevlialarm.data.MissionType
import com.mehmetmetintekin.gorevlialarm.data.SoundPack
import com.mehmetmetintekin.gorevlialarm.data.rawResId
import com.mehmetmetintekin.gorevlialarm.scheduling.AlarmScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDateTime
import java.time.format.TextStyle
import java.util.Locale

class AlarmEditViewModel(
    private val repository: AlarmRepository,
    private val scheduler: AlarmScheduler,
    private val alarmId: Int,
) : ViewModel() {

    val loaded = MutableStateFlow<Alarm?>(null)
    val isNew: Boolean get() = alarmId < 0

    init {
        viewModelScope.launch {
            loaded.value = repository.getAlarm(alarmId)
                ?: Alarm(id = repository.nextId(), hour = 7, minute = 0)
        }
    }

    fun save(alarm: Alarm, onSaved: (Alarm) -> Unit) {
        viewModelScope.launch {
            val enabled = alarm.copy(enabled = true)
            repository.upsert(enabled)
            scheduler.schedule(enabled)
            onSaved(enabled)
        }
    }

    fun delete(onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.delete(alarmId)
            scheduler.cancel(alarmId)
            onDeleted()
        }
    }

    companion object {
        fun factory(container: AppContainer, alarmId: Int) = viewModelFactory {
            initializer {
                AlarmEditViewModel(container.alarmRepository, container.alarmScheduler, alarmId)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlarmEditScreen(
    container: AppContainer,
    alarmId: Int,
    onDone: () -> Unit,
    viewModel: AlarmEditViewModel = viewModel(
        key = "edit_$alarmId",
        factory = AlarmEditViewModel.factory(container, alarmId),
    ),
) {
    val loaded by viewModel.loaded.collectAsState()
    val alarm = loaded ?: return
    val context = LocalContext.current

    // Saveable draft: a rotation or process death must not silently discard edits.
    var draft by rememberSaveable(alarm.id, stateSaver = AlarmSaver) { mutableStateOf(alarm) }
    val timeState = rememberTimePickerState(
        initialHour = alarm.hour,
        initialMinute = alarm.minute,
        is24Hour = DateFormat.is24HourFormat(context),
    )

    // One shared preview player; whatever happens on this screen, it is released on exit.
    var previewPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var previewingPack by remember { mutableStateOf<SoundPack?>(null) }
    fun stopPreview() {
        previewPlayer?.release()
        previewPlayer = null
        previewingPack = null
    }
    fun togglePreview(pack: SoundPack) {
        val wasPlaying = previewingPack == pack
        stopPreview()
        if (!wasPlaying) {
            previewPlayer = MediaPlayer.create(context, pack.rawResId())?.apply {
                setOnCompletionListener { stopPreview() }
                start()
            }
            previewingPack = if (previewPlayer != null) pack else null
        }
    }
    DisposableEffect(Unit) { onDispose { stopPreview() } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(
                            if (viewModel.isNew) R.string.edit_title_new else R.string.edit_title_edit
                        )
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onDone) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                },
                actions = {
                    if (!viewModel.isNew) {
                        IconButton(onClick = { viewModel.delete(onDone) }) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = stringResource(R.string.delete_alarm),
                            )
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            TimePicker(state = timeState)

            SectionTitle(R.string.days_section)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                DayOfWeek.entries.forEach { day ->
                    val selected = day.value in draft.repeatDays
                    FilterChip(
                        selected = selected,
                        onClick = {
                            draft = draft.copy(
                                repeatDays = if (selected) {
                                    draft.repeatDays - day.value
                                } else {
                                    draft.repeatDays + day.value
                                }
                            )
                        },
                        label = {
                            Text(day.getDisplayName(TextStyle.NARROW, Locale.getDefault()))
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            SectionTitle(R.string.mission_section)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                MissionType.entries.forEachIndexed { index, mission ->
                    SegmentedButton(
                        selected = draft.mission == mission,
                        onClick = { draft = draft.copy(mission = mission) },
                        shape = SegmentedButtonDefaults.itemShape(index, MissionType.entries.size),
                    ) {
                        Text(stringResource(missionLabel(mission)))
                    }
                }
            }

            SectionTitle(R.string.difficulty_section)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                Difficulty.entries.forEachIndexed { index, difficulty ->
                    SegmentedButton(
                        selected = draft.difficulty == difficulty,
                        onClick = { draft = draft.copy(difficulty = difficulty) },
                        shape = SegmentedButtonDefaults.itemShape(index, Difficulty.entries.size),
                    ) {
                        Text(stringResource(difficultyLabel(difficulty)))
                    }
                }
            }

            SectionTitle(R.string.sound_section)
            SoundPack.entries.forEach { pack ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = draft.soundPack == pack,
                        onClick = { draft = draft.copy(soundPack = pack) },
                    )
                    Text(
                        text = stringResource(soundPackLabel(pack)),
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { togglePreview(pack) }) {
                        Icon(
                            if (previewingPack == pack) Icons.Default.Clear else Icons.Default.PlayArrow,
                            contentDescription = stringResource(R.string.preview_sound),
                        )
                    }
                }
            }

            SectionTitle(R.string.options_section)
            OutlinedTextField(
                value = draft.label,
                onValueChange = { draft = draft.copy(label = it.take(40)) },
                label = { Text(stringResource(R.string.label_hint)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(4.dp))
            OptionSwitch(R.string.max_volume, draft.maxVolume) {
                draft = draft.copy(maxVolume = it)
            }
            OptionSwitch(R.string.vibrate, draft.vibrate) {
                draft = draft.copy(vibrate = it)
            }
            OptionSwitch(R.string.allow_snooze, draft.snoozeEnabled) {
                draft = draft.copy(snoozeEnabled = it)
            }

            Spacer(Modifier.height(20.dp))
            Button(
                onClick = {
                    stopPreview()
                    val finalAlarm = draft.copy(hour = timeState.hour, minute = timeState.minute)
                    viewModel.save(finalAlarm) { saved ->
                        Toast.makeText(
                            context,
                            context.getString(R.string.alarm_saved_toast, untilText(context, saved)),
                            Toast.LENGTH_LONG,
                        ).show()
                        onDone()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.save))
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

private val AlarmSaver = Saver<Alarm, String>(
    save = { Json.encodeToString(it) },
    restore = { Json.decodeFromString<Alarm>(it) },
)

private fun untilText(context: Context, alarm: Alarm): String {
    val duration = Duration.between(LocalDateTime.now(), alarm.nextTriggerAt())
    val hours = duration.toHours()
    val minutes = duration.toMinutes() % 60
    return if (hours > 0) {
        context.getString(R.string.duration_hours_minutes, hours, minutes)
    } else {
        context.getString(R.string.duration_minutes, minutes)
    }
}

@Composable
private fun SectionTitle(resId: Int) {
    Spacer(Modifier.height(16.dp))
    Text(
        text = stringResource(resId),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun OptionSwitch(labelRes: Int, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(labelRes), modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

private fun missionLabel(mission: MissionType): Int = when (mission) {
    MissionType.MATH -> R.string.mission_math
    MissionType.MEMORY -> R.string.mission_memory
    MissionType.TYPING -> R.string.mission_typing
}

private fun difficultyLabel(difficulty: Difficulty): Int = when (difficulty) {
    Difficulty.EASY -> R.string.difficulty_easy
    Difficulty.MEDIUM -> R.string.difficulty_medium
    Difficulty.HARD -> R.string.difficulty_hard
}

private fun soundPackLabel(pack: SoundPack): Int = when (pack) {
    SoundPack.CLASSIC -> R.string.sound_classic
    SoundPack.HARDCORE -> R.string.sound_hardcore
    SoundPack.COACH -> R.string.sound_coach
}
