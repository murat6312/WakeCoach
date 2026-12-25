package com.mehmetmetintekin.gorevlialarm.ring

import android.text.format.DateFormat
import android.view.accessibility.AccessibilityManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtMost
import androidx.compose.ui.unit.dp
import com.mehmetmetintekin.gorevlialarm.R
import com.mehmetmetintekin.gorevlialarm.data.Alarm
import com.mehmetmetintekin.gorevlialarm.data.MissionType
import com.mehmetmetintekin.gorevlialarm.ring.missions.MathMission
import com.mehmetmetintekin.gorevlialarm.ring.missions.MemoryMission
import com.mehmetmetintekin.gorevlialarm.ring.missions.TypingMission
import com.mehmetmetintekin.gorevlialarm.scheduling.AlarmEngine
import com.mehmetmetintekin.gorevlialarm.scheduling.RingSession
import com.mehmetmetintekin.gorevlialarm.ui.coach.Coach
import com.mehmetmetintekin.gorevlialarm.ui.coach.CoachLook
import com.mehmetmetintekin.gorevlialarm.ui.coach.CoachMood
import com.mehmetmetintekin.gorevlialarm.ui.parts.QuietButton
import com.mehmetmetintekin.gorevlialarm.ui.parts.SpeechBubble
import com.mehmetmetintekin.gorevlialarm.ui.theme.Palette
import java.time.ZonedDateTime
import java.time.format.TextStyle as DayStyle
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

/** How the last answer went, for the coach's face. [at] makes two wrong answers two events. */
private data class Answer(val right: Boolean, val at: Long)

/**
 * The night belongs to the coach, the cream sheet to the mission. Everything on it must be
 * reachable on any window: the sheet scrolls, the coach makes room for it, a wide window puts
 * them side by side, and the emergency stop stays in view.
 */
@Composable
fun RingScreen(
    session: RingSession,
    alarm: Alarm,
    canSnooze: Boolean,
    onSolved: () -> Unit,
    onSnooze: () -> Unit,
    onEmergencyStop: () -> Unit,
    onBusy: () -> Unit,
) {
    var touchedAt by remember { mutableLongStateOf(0L) }
    var answer by remember { mutableStateOf<Answer?>(null) }
    val trial = alarm.id == AlarmEngine.TEST_ALARM_ID
    val (mood, line) = coachNow(session, trial, touchedAt, answer)
    val busy = {
        touchedAt = System.nanoTime()
        onBusy()
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Palette.Night)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent(PointerEventPass.Initial)
                        touchedAt = System.nanoTime()
                    }
                }
            }
    ) {
        // Measured without the keyboard, so opening it never flips the layout.
        val wide = maxWidth > maxHeight
        val low = maxHeight < 480.dp
        // What stands above and below the squares needs its room: they must all be in view at once.
        val gridSide = if (wide) (maxHeight - if (low) 180.dp else 260.dp).coerceAtMost(maxWidth / 2 - 48.dp) else (maxHeight * .42f).coerceAtMost(maxWidth - 48.dp)
        val screen = WindowInsets.systemBars.union(WindowInsets.displayCutout)

        val snooze = @Composable {
            TextButton(onSnooze, Modifier.padding(top = 4.dp).heightIn(min = 48.dp)) {
                val left = alarm.snoozeLimit - session.snoozed
                Text(
                    if (alarm.snoozeLimit == 0) stringResource(R.string.snooze_button, alarm.snoozeMinutes)
                    else pluralStringResource(R.plurals.snooze_button_left, left, alarm.snoozeMinutes, left),
                    textAlign = TextAlign.Center,
                )
            }
        }
        val mission = @Composable {
            Mission(
                alarm, gridSide.coerceAtMost(420.dp), low, onSolved,
                onAnswer = { right -> answer = Answer(right, System.nanoTime()) },
                onBusy = busy,
            )
            if (canSnooze && !low) snooze()
        }
        val wayOut = @Composable {
            if (trial) QuietButton(stringResource(R.string.end_trial), onEmergencyStop, Modifier.padding(top = 12.dp).widthIn(max = 480.dp))
            else if (canSnooze && low) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f), Alignment.Center) { snooze() }
                    Box(Modifier.weight(1f), Alignment.Center) { EmergencyStop(busy, onEmergencyStop) }
                }
            } else EmergencyStop(busy, onEmergencyStop)
        }

        if (wide) {
            Row(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxHeight().windowInsetsPadding(screen.only(WindowInsetsSides.Vertical + WindowInsetsSides.Start))) {
                    CoachStage(alarm, trial, mood, line)
                }
                Sheet(
                    RoundedCornerShape(topStart = 36.dp, bottomStart = 36.dp),
                    // Below the status bar, whose light icons need the night behind them.
                    Modifier.weight(1f).fillMaxHeight().windowInsetsPadding(screen.only(WindowInsetsSides.Top)),
                    Modifier.windowInsetsPadding(screen.only(WindowInsetsSides.Bottom + WindowInsetsSides.End)).fillMaxHeight(),
                    // A low window has no room for the keyboard and the emergency stop at once.
                    keyboardBelow = low, mission, wayOut,
                )
            }
        } else {
            // The sheet ends below the status bar, also when the keyboard pushes it up.
            val density = LocalDensity.current
            val taken = with(density) { (screen.getTop(density) + WindowInsets.ime.getBottom(density)).toDp() }
            val tallest = maxHeight - maxOf(96.dp, taken)
            Column(if (low) Modifier.fillMaxSize() else Modifier.fillMaxSize().imePadding()) {
                Box(Modifier.weight(1f).fillMaxWidth().windowInsetsPadding(screen.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))) {
                    CoachStage(alarm, trial, mood, line)
                }
                Sheet(
                    RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp),
                    Modifier.fillMaxWidth().heightIn(max = tallest),
                    Modifier.windowInsetsPadding(screen.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)),
                    keyboardBelow = low, mission, wayOut,
                )
            }
        }
    }
}

/** The mission scrolls when it is too tall; the way out below it never leaves the screen. */
@Composable
private fun Sheet(
    shape: RoundedCornerShape,
    modifier: Modifier,
    inside: Modifier,
    keyboardBelow: Boolean, // the window is low
    mission: @Composable () -> Unit,
    wayOut: @Composable () -> Unit,
) {
    Surface(modifier, shape, MaterialTheme.colorScheme.background, MaterialTheme.colorScheme.onBackground) {
        Column(
            inside.padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                Modifier.weight(1f, fill = false).then(if (keyboardBelow) Modifier.imePadding() else Modifier),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(top = if (keyboardBelow) 10.dp else 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) { mission() }
            }
            wayOut()
            Spacer(Modifier.height(4.dp))
        }
    }
}

/** Clock, speech bubble and coach, as far as the space allows: the clock is always there. */
@Composable
private fun CoachStage(alarm: Alarm, trial: Boolean, mood: CoachMood, line: String) {
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        // Large text needs more room before the bubble and the coach fit under each other.
        val text = LocalDensity.current.fontScale.coerceAtLeast(1f)
        val roomy = maxHeight >= 250.dp * text
        val full = maxHeight >= 330.dp * text
        val height = maxHeight
        val besideClock = height >= 64.dp && maxWidth >= 300.dp * text
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            if (roomy) {
                Clock(alarm, trial, if (full) MaterialTheme.typography.displayLarge else MaterialTheme.typography.displayMedium)
                SpeechBubble(
                    line,
                    Modifier.padding(top = 8.dp).widthIn(max = 460.dp).fillMaxWidth(),
                    if (full) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
                )
                Coach(mood, CoachLook.ON_NIGHT, Modifier.weight(1f).widthIn(max = 420.dp).padding(top = 4.dp))
            } else if (!besideClock && height >= 64.dp * text + 100.dp) {
                // Too narrow for both side by side, too low for the bubble: the face says enough.
                Clock(alarm, trial, MaterialTheme.typography.displaySmall)
                Coach(mood, CoachLook.ON_NIGHT, Modifier.weight(1f).widthIn(max = 420.dp).padding(top = 4.dp))
            } else {
                Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    if (besideClock) {
                        Coach(mood, CoachLook.ON_NIGHT, Modifier.height((height - 8.dp).coerceAtMost(132.dp)))
                        Spacer(Modifier.width(16.dp))
                    }
                    Clock(alarm, trial, MaterialTheme.typography.displaySmall)
                }
            }
        }
    }
}

@Composable
private fun Clock(alarm: Alarm, trial: Boolean, style: TextStyle) {
    val context = LocalContext.current
    val now by produceState(ZonedDateTime.now()) {
        while (true) {
            delay(60_000L - System.currentTimeMillis() % 60_000L)
            value = ZonedDateTime.now()
        }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            DateFormat.getTimeFormat(context).format(Date.from(now.toInstant())),
            style = style, color = Palette.Cream, maxLines = 1,
        )
        Spacer(Modifier.width(16.dp))
        Column {
            Text(
                now.dayOfWeek.getDisplayName(DayStyle.FULL, Locale.getDefault()),
                style = MaterialTheme.typography.titleMedium, color = Palette.Cream, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            val label = if (trial) stringResource(R.string.test_alarm_label) else alarm.label
            if (label.isNotBlank()) {
                Text(label, style = MaterialTheme.typography.bodyMedium, color = Palette.Lavender, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** What the coach feels and says: he shouts at an empty room and quiets down for a busy one. */
@Composable
private fun coachNow(session: RingSession, trial: Boolean, touchedAt: Long, answer: Answer?): Pair<CoachMood, String> {
    var solving by remember { mutableStateOf(false) }
    LaunchedEffect(touchedAt) {
        solving = touchedAt != 0L
        delay(SOLVING_MS)
        solving = false
    }
    var reacting by remember { mutableStateOf(false) }
    LaunchedEffect(answer) {
        reacting = answer != null
        delay(REACTION_MS)
        reacting = false
    }
    val lines = stringArrayResource(R.array.ring_lines)
    var spoken by remember { mutableIntStateOf(((session.startedAt / 60_000L) % lines.size).toInt()) }
    LaunchedEffect(solving) {
        while (!solving) {
            delay(LINE_MS)
            spoken = (spoken + 1) % lines.size
        }
    }

    val resumeAt = session.resumeAt
    return when {
        reacting && answer?.right == true -> CoachMood.CHEERING to stringResource(R.string.ring_right)
        reacting -> CoachMood.ANNOYED to stringResource(R.string.ring_wrong)
        resumeAt != null -> CoachMood.WATCHING to stringResource(
            R.string.break_on_screen, DateFormat.getTimeFormat(LocalContext.current).format(Date(resumeAt)),
        )
        solving -> CoachMood.WATCHING to stringResource(R.string.ring_solving)
        trial -> CoachMood.YELLING to stringResource(R.string.ring_trial)
        else -> CoachMood.YELLING to lines[spoken]
    }
}

@Composable
private fun Mission(
    alarm: Alarm,
    gridSide: Dp,
    low: Boolean,
    onSolved: () -> Unit,
    onAnswer: (Boolean) -> Unit,
    onBusy: () -> Unit,
) {
    // A pattern that flashes for two seconds cannot be explored by ear: math takes its place.
    val context = LocalContext.current
    val screenReader = remember {
        context.getSystemService(AccessibilityManager::class.java).isTouchExplorationEnabled
    }
    val type = if (screenReader && alarm.mission == MissionType.MEMORY) MissionType.MATH else alarm.mission
    // alarm.id: missions restart cleanly if another alarm takes over the screen.
    Box(Modifier.widthIn(max = 480.dp)) {
        when (type) {
            MissionType.MATH -> MathMission(alarm.id, alarm.difficulty, low, onAnswer, onSolved)
            MissionType.MEMORY -> MemoryMission(alarm.id, alarm.difficulty, gridSide, onAnswer, onSolved)
            MissionType.TYPING -> TypingMission(alarm.id, alarm.difficulty, low, onTyping = onBusy, onAnswer, onSolved)
        }
    }
}

/** As long as the sound stays low after a touch, see RingPlayer. */
private const val SOLVING_MS = 15_000L
private const val REACTION_MS = 1_800L
private const val LINE_MS = 9_000L
