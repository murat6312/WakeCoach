package com.mehmetmetintekin.gorevlialarm.ring

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.mehmetmetintekin.gorevlialarm.R
import com.mehmetmetintekin.gorevlialarm.WakeCoachApp
import com.mehmetmetintekin.gorevlialarm.data.Alarm
import com.mehmetmetintekin.gorevlialarm.data.MissionType
import com.mehmetmetintekin.gorevlialarm.ring.missions.MathMission
import com.mehmetmetintekin.gorevlialarm.ring.missions.MemoryMission
import com.mehmetmetintekin.gorevlialarm.ring.missions.TypingMission
import com.mehmetmetintekin.gorevlialarm.scheduling.AlarmReceiver
import com.mehmetmetintekin.gorevlialarm.scheduling.AlarmRingService
import com.mehmetmetintekin.gorevlialarm.scheduling.AlarmScheduler
import com.mehmetmetintekin.gorevlialarm.ui.theme.WakeCoachTheme
import kotlinx.coroutines.launch

class RingActivity : ComponentActivity() {

    private var alarmState = mutableStateOf<Alarm?>(null)

    private val ringStoppedReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            // Service stopped (solved elsewhere, snoozed, or safety timeout): close the wall.
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        showOverLockscreen()
        // While ringing, back navigation is intentionally a no-op: solve the mission instead.
        onBackPressedDispatcher.addCallback(this) {}
        ContextCompat.registerReceiver(
            this,
            ringStoppedReceiver,
            IntentFilter(AlarmRingService.ACTION_RING_STOPPED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        loadAlarm(intent.getIntExtra(AlarmReceiver.EXTRA_ALARM_ID, Int.MIN_VALUE))

        setContent {
            WakeCoachTheme(darkTheme = true) {
                val alarm by alarmState
                alarm?.let {
                    RingScreen(
                        // Missions restart cleanly if another alarm takes over the screen.
                        alarmKey = it.id,
                        alarm = it,
                        showSnooze = it.snoozeEnabled && it.id != AlarmScheduler.TEST_ALARM_ID,
                        onSolved = { stopRinging(it.id) },
                        onSnooze = { snooze(it.id) },
                    )
                }
            }
        }
    }

    /** singleInstance: a second alarm firing while we ring lands here, not in onCreate. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        loadAlarm(intent.getIntExtra(AlarmReceiver.EXTRA_ALARM_ID, Int.MIN_VALUE))
    }

    private fun loadAlarm(alarmId: Int) {
        if (alarmId == Int.MIN_VALUE) return
        val container = WakeCoachApp.container(this)
        // DPS mirror is synchronous and readable before first unlock.
        val cached = container.alarmRepository.directBootCache.get(alarmId)
        if (cached != null) {
            alarmState.value = cached
        } else {
            lifecycleScope.launch {
                alarmState.value =
                    runCatching { container.alarmRepository.getAlarm(alarmId) }.getOrNull()
                        ?: Alarm(id = alarmId, hour = 0, minute = 0, label = getString(R.string.test_alarm_label))
            }
        }
        // If the receiver could not start the FGS from the background (inexact fallback path),
        // start it from the foreground now. The service ignores duplicate starts for the
        // alarm it is already ringing.
        runCatching {
            ContextCompat.startForegroundService(this, AlarmRingService.startIntent(this, alarmId))
        }
    }

    private fun showOverLockscreen() {
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        getSystemService(KeyguardManager::class.java).requestDismissKeyguard(this, null)
    }

    private fun stopRinging(alarmId: Int) {
        startService(AlarmRingService.stopIntent(this, alarmId))
        finish()
    }

    private fun snooze(alarmId: Int) {
        startService(AlarmRingService.snoozeIntent(this, alarmId))
        finish()
    }

    override fun onDestroy() {
        unregisterReceiver(ringStoppedReceiver)
        super.onDestroy()
    }

    companion object {
        fun intent(context: Context, alarmId: Int): Intent =
            Intent(context, RingActivity::class.java)
                .putExtra(AlarmReceiver.EXTRA_ALARM_ID, alarmId)
    }
}

@Composable
private fun RingScreen(
    alarmKey: Int,
    alarm: Alarm,
    showSnooze: Boolean,
    onSolved: () -> Unit,
    onSnooze: () -> Unit,
) {
    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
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
            Spacer(Modifier.height(32.dp))

            when (alarm.mission) {
                MissionType.MATH -> MathMission(alarmKey, alarm.difficulty, onSuccess = onSolved)
                MissionType.MEMORY -> MemoryMission(alarmKey, alarm.difficulty, onSuccess = onSolved)
                MissionType.TYPING -> TypingMission(alarmKey, alarm.difficulty, onSuccess = onSolved)
            }

            if (showSnooze) {
                Spacer(Modifier.height(24.dp))
                TextButton(onClick = onSnooze, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.snooze_button, AlarmScheduler.SNOOZE_MINUTES))
                }
            }
        }
    }
}
