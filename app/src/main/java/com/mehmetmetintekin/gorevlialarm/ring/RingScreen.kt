package com.mehmetmetintekin.gorevlialarm.ring

import android.text.format.DateFormat
import android.view.accessibility.AccessibilityManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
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
import java.util.Date

/**
 * Everything on this screen must be reachable on any window: the mission scrolls, the memory
 * grid fits both ways, a wide window gets two columns, and the emergency stop stays in view.
 */
@Composable
fun RingScreen(
    session: RingSession,
    alarm: Alarm,
    showSnooze: Boolean,
    onSolved: () -> Unit,
    onSnooze: () -> Unit,
    onEmergencyStop: () -> Unit,
    onBusy: () -> Unit,
) {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout))
                .padding(horizontal = 24.dp, vertical = 12.dp)
        ) {
            // Measured without the keyboard, so opening it never flips the layout.
            val wide = maxWidth > maxHeight
            val low = maxHeight < 480.dp
            val gridSide = if (wide) (maxHeight - 72.dp).coerceAtMost(maxWidth / 2 - 24.dp) else (maxHeight * 0.5f).coerceAtMost(maxWidth)

            val mission = @Composable { Mission(alarm, gridSide.coerceAtMost(480.dp), low, onSolved, onBusy) }
            if (wide) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    Column(Modifier.weight(1f).fillMaxHeight()) {
                        Scrolling(Modifier.weight(1f)) {
                            Header(session, alarm)
                            if (showSnooze) SnoozeButton(onSnooze)
                        }
                        EmergencyStop(onBusy, onEmergencyStop)
                    }
                    Scrolling(Modifier.weight(1f).imePadding()) { mission() }
                }
            } else {
                // A low window has no room for the keyboard and the emergency stop at once.
                Column(if (low) Modifier.fillMaxSize() else Modifier.fillMaxSize().imePadding()) {
                    Scrolling(if (low) Modifier.weight(1f).imePadding() else Modifier.weight(1f)) {
                        Header(session, alarm)
                        Spacer(Modifier.height(24.dp))
                        mission()
                        if (showSnooze) SnoozeButton(onSnooze)
                    }
                    EmergencyStop(onBusy, onEmergencyStop)
                }
            }
        }
    }
}

/** Centred while it fits, scrolls when it does not. */
@Composable
private fun Scrolling(modifier: Modifier, content: @Composable () -> Unit) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) { content() }
    }
}

@Composable
private fun Header(session: RingSession, alarm: Alarm) {
    Text(
        text = stringResource(R.string.ring_headline),
        style = MaterialTheme.typography.headlineLarge,
        color = MaterialTheme.colorScheme.primary,
        textAlign = TextAlign.Center,
    )
    if (alarm.label.isNotBlank()) {
        Spacer(Modifier.height(8.dp))
        Text(
            text = alarm.label,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
    }
    session.resumeAt?.let { resumeAt ->
        Spacer(Modifier.height(8.dp))
        val time = DateFormat.getTimeFormat(LocalContext.current).format(Date(resumeAt))
        Text(
            text = stringResource(R.string.break_on_screen, time),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun Mission(alarm: Alarm, gridSide: Dp, low: Boolean, onSolved: () -> Unit, onBusy: () -> Unit) {
    // A pattern that flashes for two seconds cannot be explored by ear: math takes its place.
    val context = LocalContext.current
    val screenReader = remember {
        context.getSystemService(AccessibilityManager::class.java).isTouchExplorationEnabled
    }
    val type = if (screenReader && alarm.mission == MissionType.MEMORY) MissionType.MATH else alarm.mission
    // alarm.id: missions restart cleanly if another alarm takes over the screen.
    Box(Modifier.widthIn(max = 480.dp)) {
        when (type) {
            MissionType.MATH -> MathMission(alarm.id, alarm.difficulty, low, onSuccess = onSolved)
            MissionType.MEMORY -> MemoryMission(alarm.id, alarm.difficulty, gridSide, onSuccess = onSolved)
            MissionType.TYPING -> TypingMission(alarm.id, alarm.difficulty, low, onTyping = onBusy, onSuccess = onSolved)
        }
    }
}

@Composable
private fun SnoozeButton(onSnooze: () -> Unit) {
    Spacer(Modifier.height(16.dp))
    TextButton(onClick = onSnooze, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.snooze_button, AlarmEngine.SNOOZE_MINUTES))
    }
}
