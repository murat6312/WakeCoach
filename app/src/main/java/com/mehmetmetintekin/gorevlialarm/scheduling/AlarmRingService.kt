package com.mehmetmetintekin.gorevlialarm.scheduling

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.UserManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.mehmetmetintekin.gorevlialarm.R
import com.mehmetmetintekin.gorevlialarm.WakeCoachApp
import com.mehmetmetintekin.gorevlialarm.data.Alarm
import com.mehmetmetintekin.gorevlialarm.data.SoundPack
import com.mehmetmetintekin.gorevlialarm.data.rawResId
import com.mehmetmetintekin.gorevlialarm.ring.RingActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Foreground service (mediaPlayback) that plays the alarm sound at alarm-stream volume,
 * vibrates, and posts the full-screen-intent notification that launches [RingActivity].
 * Sound stops ONLY via ACTION_STOP (mission solved), ACTION_SNOOZE, or the safety timeout.
 *
 * Reliability contract:
 *  - START_REDELIVER_INTENT: if the process is killed mid-ring, the system restarts the
 *    service with the original intent and the ring resumes.
 *  - Alarm data is read from the DPS mirror first, so ringing works before first unlock.
 *  - Stop/snooze intents carry the alarm id; commands for a different (stale) alarm are ignored.
 */
class AlarmRingService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val handler = Handler(Looper.getMainLooper())
    private val autoStopRunnable = Runnable { stopRinging(missed = true) }

    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var previousAlarmVolume = -1
    private var currentAlarmId = Int.MIN_VALUE

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                val targetId = intent.getIntExtra(AlarmReceiver.EXTRA_ALARM_ID, currentAlarmId)
                if (targetId == currentAlarmId || currentAlarmId == Int.MIN_VALUE) {
                    stopRinging(missed = false)
                }
                return START_NOT_STICKY
            }
            ACTION_SNOOZE -> {
                val targetId = intent.getIntExtra(AlarmReceiver.EXTRA_ALARM_ID, currentAlarmId)
                if (targetId != Int.MIN_VALUE) {
                    WakeCoachApp.container(this).alarmScheduler.scheduleSnooze(targetId)
                }
                if (targetId == currentAlarmId || currentAlarmId == Int.MIN_VALUE) {
                    stopRinging(missed = false)
                }
                return START_NOT_STICKY
            }
        }

        val alarmId = intent?.getIntExtra(AlarmReceiver.EXTRA_ALARM_ID, Int.MIN_VALUE) ?: Int.MIN_VALUE
        if (alarmId == Int.MIN_VALUE) {
            // Malformed start; nothing to ring. (Redelivery keeps the real intent alive,
            // so unlike START_STICKY there is no silent-alarm path through here.)
            stopSelf(startId)
            return START_NOT_STICKY
        }
        if (alarmId == currentAlarmId && mediaPlayer != null) {
            // Already ringing this alarm (RingActivity re-ensures the service is up):
            // don't restart the audio mid-mission.
            return START_REDELIVER_INTENT
        }
        currentAlarmId = alarmId

        // Must reach startForeground quickly; the notification is enriched once the alarm loads.
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            buildRingNotification(alarmId, label = null),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        )
        acquireWakeLock()

        scope.launch {
            // Whatever goes wrong while preparing playback, never crash the process —
            // a crashing alarm is a silent alarm.
            runCatching {
                val container = WakeCoachApp.container(this@AlarmRingService)
                val cache = container.alarmRepository.directBootCache
                val unlocked = getSystemService(UserManager::class.java).isUserUnlocked
                val alarm = cache.get(alarmId)
                    ?: (if (unlocked) runCatching { container.alarmRepository.getAlarm(alarmId) }.getOrNull() else null)
                    ?: testAlarmOrNull(alarmId)
                if (alarm == null) {
                    stopRinging(missed = false)
                    return@launch
                }
                // Keep persisted state correct up-front, even if the user later force-stops
                // the app: repeating alarms advance, one-shots switch off. Idempotent on
                // START_REDELIVER_INTENT re-runs.
                if (alarmId != AlarmScheduler.TEST_ALARM_ID) {
                    if (alarm.isRepeating) {
                        container.alarmScheduler.schedule(alarm)
                    } else {
                        cache.setEnabled(alarmId, false)
                        if (unlocked) {
                            runCatching { container.alarmRepository.setEnabled(alarmId, false) }
                        }
                    }
                }
                startPlayback(alarm)
                notificationManager().notify(NOTIFICATION_ID, buildRingNotification(alarmId, alarm.label))
                launchRingActivity(alarmId)
            }.onFailure {
                // Last-ditch wake signal: vibration needs no I/O.
                runCatching { startVibration() }
            }
        }

        handler.removeCallbacks(autoStopRunnable)
        handler.postDelayed(autoStopRunnable, AUTO_STOP_AFTER_MS)
        return START_REDELIVER_INTENT
    }

    /** The onboarding test alarm is not persisted; synthesize one so the full flow still runs. */
    private fun testAlarmOrNull(alarmId: Int): Alarm? =
        if (alarmId == AlarmScheduler.TEST_ALARM_ID) {
            Alarm(id = alarmId, hour = 0, minute = 0, label = getString(R.string.test_alarm_label))
        } else {
            null
        }

    private fun startPlayback(alarm: Alarm) {
        releasePlayback()
        val audioManager = getSystemService(AudioManager::class.java)
        if (alarm.maxVolume) {
            runCatching {
                previousAlarmVolume = audioManager.getStreamVolume(AudioManager.STREAM_ALARM)
                audioManager.setStreamVolume(
                    AudioManager.STREAM_ALARM,
                    audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM),
                    0
                )
            }
        }
        mediaPlayer = createPlayer(alarm.soundPack)
        // Vibrate when asked to — and always when audio could not start at all.
        if (alarm.vibrate || mediaPlayer == null) startVibration()
    }

    /** Tries the chosen pack, then the device default alarm sound. Never throws. */
    private fun createPlayer(pack: SoundPack): MediaPlayer? {
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val candidates = listOfNotNull(
            Uri.parse("android.resource://$packageName/${pack.rawResId()}"),
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
        )
        for (uri in candidates) {
            val player = MediaPlayer()
            try {
                player.setAudioAttributes(attributes)
                player.isLooping = true
                player.setDataSource(this, uri)
                player.setOnErrorListener { failed, _, _ ->
                    // Async playback failure mid-ring: keep the user waking up via vibration.
                    runCatching { failed.release() }
                    if (mediaPlayer === failed) mediaPlayer = null
                    startVibration()
                    true
                }
                player.prepare()
                player.start()
                return player
            } catch (e: Exception) {
                runCatching { player.release() }
            }
        }
        return null
    }

    private fun startVibration() {
        if (vibrator != null) return
        vibrator = if (Build.VERSION.SDK_INT >= 31) {
            getSystemService(VibratorManager::class.java).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Vibrator::class.java)
        }
        vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 800, 400), 0))
    }

    private fun launchRingActivity(alarmId: Int) {
        // The full-screen intent covers the locked/screen-off case. When the phone is unlocked
        // and in use, try a direct launch too; if the OS blocks it, the heads-up remains.
        try {
            startActivity(
                RingActivity.intent(this, alarmId).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Exception) {
        }
    }

    private fun buildRingNotification(alarmId: Int, label: String?): Notification {
        val fullScreenIntent = PendingIntent.getActivity(
            this,
            alarmId,
            RingActivity.intent(this, alarmId),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, WakeCoachApp.ALARM_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_alarm)
            .setContentTitle(getString(R.string.ring_notification_title))
            .setContentText(label?.takeIf { it.isNotBlank() } ?: getString(R.string.ring_notification_text))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setOngoing(true)
            .setContentIntent(fullScreenIntent)
            .setFullScreenIntent(fullScreenIntent, true)
            .build()
    }

    private fun stopRinging(missed: Boolean) {
        handler.removeCallbacks(autoStopRunnable)
        releasePlayback()
        currentAlarmId = Int.MIN_VALUE
        notificationManager().cancel(AlarmReceiver.FALLBACK_NOTIFICATION_ID)
        if (missed) {
            notificationManager().notify(
                MISSED_NOTIFICATION_ID,
                NotificationCompat.Builder(this, WakeCoachApp.ALARM_CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_notification_alarm)
                    .setContentTitle(getString(R.string.missed_alarm_title))
                    .setContentText(getString(R.string.missed_alarm_text))
                    .setAutoCancel(true)
                    .build()
            )
        }
        sendBroadcast(Intent(ACTION_RING_STOPPED).setPackage(packageName))
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun releasePlayback() {
        mediaPlayer?.run {
            runCatching { stop() }
            release()
        }
        mediaPlayer = null
        vibrator?.cancel()
        vibrator = null
        if (previousAlarmVolume >= 0) {
            runCatching {
                getSystemService(AudioManager::class.java)
                    .setStreamVolume(AudioManager.STREAM_ALARM, previousAlarmVolume, 0)
            }
            previousAlarmVolume = -1
        }
    }

    private fun acquireWakeLock() {
        if (wakeLock == null) {
            wakeLock = getSystemService(PowerManager::class.java)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "wakecoach:ring")
        }
        wakeLock?.takeIf { !it.isHeld }?.acquire(AUTO_STOP_AFTER_MS + 30_000L)
    }

    private fun notificationManager() = getSystemService(NotificationManager::class.java)

    override fun onDestroy() {
        handler.removeCallbacks(autoStopRunnable)
        releasePlayback()
        wakeLock?.takeIf { it.isHeld }?.release()
        wakeLock = null
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_STOP = "com.mehmetmetintekin.gorevlialarm.action.STOP_RING"
        const val ACTION_SNOOZE = "com.mehmetmetintekin.gorevlialarm.action.SNOOZE"
        const val ACTION_RING_STOPPED = "com.mehmetmetintekin.gorevlialarm.action.RING_STOPPED"
        private const val NOTIFICATION_ID = 1
        private const val MISSED_NOTIFICATION_ID = 2
        private const val AUTO_STOP_AFTER_MS = 10 * 60_000L

        fun startIntent(context: Context, alarmId: Int): Intent =
            Intent(context, AlarmRingService::class.java)
                .putExtra(AlarmReceiver.EXTRA_ALARM_ID, alarmId)

        fun stopIntent(context: Context, alarmId: Int): Intent =
            Intent(context, AlarmRingService::class.java)
                .setAction(ACTION_STOP)
                .putExtra(AlarmReceiver.EXTRA_ALARM_ID, alarmId)

        fun snoozeIntent(context: Context, alarmId: Int): Intent =
            Intent(context, AlarmRingService::class.java)
                .setAction(ACTION_SNOOZE)
                .putExtra(AlarmReceiver.EXTRA_ALARM_ID, alarmId)
    }
}
