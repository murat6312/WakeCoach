package com.mehmetmetintekin.gorevlialarm.scheduling

import android.app.Notification
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import androidx.core.app.ServiceCompat
import com.mehmetmetintekin.gorevlialarm.AppContainer
import com.mehmetmetintekin.gorevlialarm.WakeCoachApp
import com.mehmetmetintekin.gorevlialarm.ring.RingActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Foreground service (mediaPlayback) that rings the engine's current session: sound,
 * vibration, and the full-screen notification that opens [RingActivity]. It holds no state of
 * its own. What to ring is read from disk, so a new process carries on where the old one died,
 * also before the first unlock. The engine stops it; a round that is over is reported back.
 */
class AlarmRingService : Service() {

    private lateinit var container: AppContainer
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val handler = Handler(Looper.getMainLooper())
    private val roundOver = Runnable { container.engine.roundOver() }

    private var player: RingPlayer? = null
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        container = WakeCoachApp.container(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val session = container.engine.session.value?.takeIf { it.resumeAt == null }
        val alarm = session?.let { container.alarmFor(it.alarmId) }
        if (!enterForeground(alarm?.label) || session == null || alarm == null) {
            // Refused, or nothing to ring (any more). If an alarm is due, the engine's check a
            // few seconds from now starts us again, with the permission an exact alarm carries.
            stopSelf()
            return START_NOT_STICKY
        }
        if (ringingAlarmId == alarm.id) return START_STICKY
        ringingAlarmId = alarm.id

        holdWakeLock()
        player?.stop()
        player = RingPlayer(
            this, alarm, container.engineState, container.sounds,
            // Whoever slept through a whole round gets the next one at full volume.
            quietStartAt = session.startedAt.takeIf { alarm.gradual && session.round == 1 },
        ) { container.lastTouchAt }.also { it.start() }

        handler.removeCallbacks(roundOver)
        handler.postDelayed(roundOver, (session.roundEndsAt - System.currentTimeMillis()).coerceIn(0, AlarmEngine.ROUND_MS))

        scope.launch {
            container.ringScreenOpen.collect { enterForeground(alarm.label) }
        }
        openRingScreen()
        return START_STICKY
    }

    private fun enterForeground(label: String?): Boolean {
        val onScreen = container.ringScreenOpen.value
        val notification: Notification = AndroidPhone.ringNotification(this, label, onScreen)
        return try {
            // Two ids: changing the id is what takes down a banner that is already showing.
            ServiceCompat.startForeground(
                this,
                if (onScreen) QUIET_NOTIFICATION_ID else NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
            true
        } catch (e: IllegalStateException) {
            // Android 12+ may refuse a service the system restarted by itself.
            false
        }
    }

    private fun openRingScreen() {
        // The full-screen intent covers a locked phone. When the phone is in use, try a direct
        // launch too; if the system blocks it, the notification banner remains.
        runCatching { startActivity(RingActivity.intent(this).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    private fun holdWakeLock() {
        val lock = wakeLock ?: getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "wakecoach:ring")
            .also { it.setReferenceCounted(false); wakeLock = it }
        lock.acquire(AlarmEngine.ROUND_MS + 30_000L)
    }

    override fun onDestroy() {
        ringingAlarmId = null
        handler.removeCallbacks(roundOver)
        scope.cancel()
        player?.stop()
        wakeLock?.release()
        super.onDestroy()
    }

    companion object {
        private const val NOTIFICATION_ID = 1
        private const val QUIET_NOTIFICATION_ID = 5

        /** The alarm sounding right now in this process, if any. */
        var ringingAlarmId: Int? = null
            private set
    }
}
