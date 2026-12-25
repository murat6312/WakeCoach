package com.mehmetmetintekin.gorevlialarm.ring

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.lifecycleScope
import com.mehmetmetintekin.gorevlialarm.WakeCoachApp
import com.mehmetmetintekin.gorevlialarm.scheduling.AlarmEngine
import com.mehmetmetintekin.gorevlialarm.scheduling.RingSession
import com.mehmetmetintekin.gorevlialarm.ui.theme.WakeCoachTheme
import kotlinx.coroutines.launch

/** The wall between the user and silence. Shows the engine's session; closes when it ends. */
class RingActivity : ComponentActivity() {

    private val container by lazy { WakeCoachApp.container(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        showOverLockscreen()
        volumeControlStream = AudioManager.STREAM_ALARM
        // While ringing, back navigation is intentionally a no-op: solve the mission instead.
        onBackPressedDispatcher.addCallback(this) {}

        lifecycleScope.launch {
            var previous: RingSession? = null
            container.engine.session.collect { session ->
                val breakStarted = session?.resumeAt != null && previous?.resumeAt == null && previous != null
                // Nobody there when a break starts: let the screen go dark until the next round.
                if (session == null || (breakStarted && !isInUse())) finish()
                previous = session
            }
        }

        setContent {
            WakeCoachTheme(darkTheme = true) {
                val session by container.engine.session.collectAsState()
                val current = session
                val alarm = current?.let { container.alarmFor(it.alarmId) }
                if (current != null && alarm != null) {
                    RingScreen(
                        session = current,
                        alarm = alarm,
                        showSnooze = alarm.snoozeEnabled && alarm.id != AlarmEngine.TEST_ALARM_ID,
                        onSolved = container.engine::solved,
                        onSnooze = container.engine::snooze,
                        onEmergencyStop = container.engine::emergencyStop,
                        onBusy = ::markInUse,
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        container.ringScreenOpen.value = true
        // The system may have refused to start the sound from the background; now it cannot.
        container.engine.ensureRinging()
    }

    override fun onStop() {
        container.ringScreenOpen.value = false
        super.onStop()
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
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        markInUse()
        return super.dispatchTouchEvent(event)
    }

    /** With "ring at maximum volume" the side keys do nothing at all, not even to the media volume. */
    @SuppressLint("RestrictedApi") // Public in Activity; lint mistakes it for androidx's own copy.
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode in VOLUME_KEYS) {
            val alarm = container.engine.session.value?.let { container.alarmFor(it.alarmId) }
            if (alarm?.maxVolume == true) return true
        }
        return super.dispatchKeyEvent(event)
    }

    private fun markInUse() {
        container.lastTouchAt = SystemClock.elapsedRealtime()
    }

    private fun isInUse() = SystemClock.elapsedRealtime() - container.lastTouchAt < 60_000

    companion object {
        private val VOLUME_KEYS =
            setOf(KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_VOLUME_MUTE)

        fun intent(context: Context): Intent = Intent(context, RingActivity::class.java)
    }
}
