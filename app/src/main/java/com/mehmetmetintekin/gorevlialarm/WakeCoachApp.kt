package com.mehmetmetintekin.gorevlialarm

import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Process
import android.os.SystemClock
import com.mehmetmetintekin.gorevlialarm.data.Alarm
import com.mehmetmetintekin.gorevlialarm.data.AlarmStore
import com.mehmetmetintekin.gorevlialarm.data.AppPrefs
import com.mehmetmetintekin.gorevlialarm.data.DeviceFile
import com.mehmetmetintekin.gorevlialarm.data.PremiumGate
import com.mehmetmetintekin.gorevlialarm.scheduling.AlarmEngine
import com.mehmetmetintekin.gorevlialarm.scheduling.AndroidPhone
import kotlinx.coroutines.flow.MutableStateFlow

class AppContainer(private val context: Context) {
    /** What is ringing, planned and snoozed. Belongs to this phone, so it is not backed up. */
    val engineState = DeviceFile(context, "wakecoach_engine")
    val alarmStore = AlarmStore(DeviceFile(context, "wakecoach_dps"), DeviceFile(context, "wakecoach_dps_backup"))
    val engine = AlarmEngine(alarmStore, engineState, AndroidPhone(context, engineState))
    val prefs = AppPrefs(context)
    val premiumGate = PremiumGate(prefs)

    /** Shared by the ring screen and the ringing service, which live in the same process. */
    val ringScreenOpen = MutableStateFlow(false)
    /** elapsedRealtime of the last touch on the ring screen: the alarm is quieter while solving. */
    var lastTouchAt = 0L

    /** The trial alarm of the onboarding is not in the list; it rings with the defaults. */
    fun alarmFor(id: Int): Alarm? = alarmStore.get(id)
        ?: Alarm(id = id, hour = 0, minute = 0, label = context.getString(R.string.test_alarm_label))
            .takeIf { id == AlarmEngine.TEST_ALARM_ID }
}

class WakeCoachApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(applicationContext)
        createChannels()
        keepRingingAfterRepeatedCrashes()
    }

    /**
     * After a second crash within two minutes the system shows "keeps stopping" and delivers
     * nothing more to the app, so a ringing alarm would go silent for good. The first crash is
     * reported as usual; a further one while ringing only ends the process, and the engine's
     * next check brings the alarm back.
     */
    private fun keepRingingAfterRepeatedCrashes() {
        val report = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            val now = SystemClock.elapsedRealtime()
            val previous = container.engineState.get(KEY_LAST_CRASH)?.toLongOrNull()
            container.engineState.put(KEY_LAST_CRASH, now.toString())
            val repeated = previous != null && now - previous in 0..3 * 60_000L
            if (repeated && container.engine.session.value != null) Process.killProcess(Process.myPid())
            else report?.uncaughtException(thread, error)
        }
    }

    private fun createChannels() {
        val ringing = NotificationChannel(
            ALARM_CHANNEL_ID,
            getString(R.string.alarm_channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = getString(R.string.alarm_channel_description)
            // Sound and vibration come from AlarmRingService, not the notification.
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        val quiet = NotificationChannel(
            QUIET_CHANNEL_ID,
            getString(R.string.quiet_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.quiet_channel_description)
            setShowBadge(false)
        }
        val info = NotificationChannel(
            INFO_CHANNEL_ID,
            getString(R.string.info_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = getString(R.string.info_channel_description)
        }
        getSystemService(NotificationManager::class.java)
            .createNotificationChannels(listOf(ringing, quiet, info))
    }

    companion object {
        private const val KEY_LAST_CRASH = "last_crash"

        const val ALARM_CHANNEL_ID = "wakecoach_alarm"
        const val QUIET_CHANNEL_ID = "wakecoach_ring_open"
        const val INFO_CHANNEL_ID = "wakecoach_info"

        fun container(context: Context): AppContainer =
            (context.applicationContext as WakeCoachApp).container
    }
}
