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
import com.mehmetmetintekin.gorevlialarm.data.Difficulty
import com.mehmetmetintekin.gorevlialarm.data.PremiumGate
import com.mehmetmetintekin.gorevlialarm.data.SoundLibrary
import com.mehmetmetintekin.gorevlialarm.scheduling.AlarmEngine
import com.mehmetmetintekin.gorevlialarm.scheduling.AndroidPhone
import com.mehmetmetintekin.gorevlialarm.scheduling.EveningNotices
import java.util.Date
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext

class AppContainer(private val context: Context) {
    /** What is ringing, planned and snoozed. Belongs to this phone, so it is not backed up. */
    val engineState = DeviceFile(context, "wakecoach_engine")
    val alarmStore = AlarmStore(DeviceFile(context, "wakecoach_dps"), DeviceFile(context, "wakecoach_dps_backup"))
    val engine = AlarmEngine(alarmStore, engineState, AndroidPhone(context, engineState))
    val prefs = AppPrefs(context)
    val sounds = SoundLibrary(context)
    val premiumGate = PremiumGate(prefs)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val evening = EveningNotices(context, engine, prefs, engineState, scope)

    /** Kept here, so that turning the phone does not mean reading them again. Null until read. */
    val theme = prefs.theme.stateIn(scope, SharingStarted.Lazily, null)
    val onboardingDone = prefs.onboardingCompleted.stateIn(scope, SharingStarted.Lazily, null)

    /** Shared by the ring screen and the ringing service, which live in the same process. */
    val ringScreenOpen = MutableStateFlow(false)
    /** elapsedRealtime of the last touch on the ring screen: the alarm is quieter while solving. */
    var lastTouchAt = 0L

    /** Shown with "undo" in the list, wherever it was deleted. */
    val justDeleted = MutableStateFlow<Alarm?>(null)

    fun delete(alarm: Alarm) {
        engine.delete(alarm.id)
        justDeleted.value = alarm
    }

    /** On disk: the trial must not turn loud because the process died within its 15 seconds. */
    var trialIsQuiet: Boolean
        get() = engineState.get(KEY_QUIET_TRIAL) != null
        set(value) = engineState.put(KEY_QUIET_TRIAL, if (value) "1" else null)

    /** The trial alarm is not in the list; it comes with an easy mission. */
    fun alarmFor(id: Int): Alarm? = alarmStore.get(id)
        ?: Alarm(
            id = id, hour = 0, minute = 0, label = context.getString(R.string.test_alarm_label),
            difficulty = Difficulty.EASY, maxVolume = !trialIsQuiet, gradual = trialIsQuiet,
        ).takeIf { id == AlarmEngine.TEST_ALARM_ID }

    /** Forgets copied sounds that no alarm uses any more. */
    suspend fun cleanSounds() {
        val used = alarmStore.alarms.value + prefs.defaults.first() + listOfNotNull(justDeleted.value)
        withContext(Dispatchers.IO) { sounds.clean(used.mapNotNull { it.customSound }) }
    }

    private companion object {
        const val KEY_QUIET_TRIAL = "quiet_trial"
    }
}

class WakeCoachApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(applicationContext)
        createChannels()
        keepRingingAfterRepeatedCrashes()
        container.evening.start()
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
            // Stays on the phone; the user can see it in the mail before reporting a problem.
            container.engineState.put(KEY_LAST_ERROR, "${Date()}: " + error.stackTraceToString().take(1_500))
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
        val check = NotificationChannel(
            CHECK_CHANNEL_ID,
            getString(R.string.check_channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = getString(R.string.check_channel_description)
            enableVibration(true)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        val bedtime = NotificationChannel(
            BEDTIME_CHANNEL_ID,
            getString(R.string.bedtime_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = getString(R.string.bedtime_channel_description)
            setShowBadge(false)
        }
        getSystemService(NotificationManager::class.java)
            .createNotificationChannels(listOf(ringing, quiet, info, check, bedtime))
    }

    companion object {
        private const val KEY_LAST_CRASH = "last_crash"
        const val KEY_LAST_ERROR = "last_error"

        const val ALARM_CHANNEL_ID = "wakecoach_alarm"
        const val QUIET_CHANNEL_ID = "wakecoach_ring_open"
        const val INFO_CHANNEL_ID = "wakecoach_info"
        const val CHECK_CHANNEL_ID = "wakecoach_check"
        const val BEDTIME_CHANNEL_ID = "wakecoach_bedtime"

        fun container(context: Context): AppContainer =
            (context.applicationContext as WakeCoachApp).container
    }
}
