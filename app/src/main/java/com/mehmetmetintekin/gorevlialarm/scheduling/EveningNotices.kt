package com.mehmetmetintekin.gorevlialarm.scheduling

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.UserManager
import androidx.core.app.NotificationCompat
import com.mehmetmetintekin.gorevlialarm.MainActivity
import com.mehmetmetintekin.gorevlialarm.R
import com.mehmetmetintekin.gorevlialarm.WakeCoachApp
import com.mehmetmetintekin.gorevlialarm.data.AppPrefs
import com.mehmetmetintekin.gorevlialarm.data.Evening
import com.mehmetmetintekin.gorevlialarm.data.KeyValue
import com.mehmetmetintekin.gorevlialarm.ui.durationText
import com.mehmetmetintekin.gorevlialarm.ui.timeText
import java.time.LocalTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

enum class EveningNotice { BATTERY, BEDTIME, LAST_BEDTIME }

/** After this many reminders in a row that nobody reacted to, the coach stops reminding. */
const val PATIENCE = 3

/**
 * What to say the evening before an alarm, if anything. An empty battery comes first: it is the
 * one thing that keeps the alarm from ringing. But it is no reason to make a sound at five in the
 * morning, which is the "evening" of an alarm in the early afternoon.
 */
fun eveningNotice(settings: Evening, battery: Int, charging: Boolean, ignored: Int, hour: Int): EveningNotice? = when {
    settings.batteryWarning && battery in 0..20 && !charging && hour !in 3..16 -> EveningNotice.BATTERY
    !settings.reminder || ignored >= PATIENCE -> null
    ignored == PATIENCE - 1 -> EveningNotice.LAST_BEDTIME
    else -> EveningNotice.BEDTIME
}

/** When to look at the phone before an alarm at [next]; null when there is nothing to look for. */
fun eveningAt(next: Long?, settings: Evening): Long? =
    next?.minus(settings.lead * 60_000L)?.takeIf { settings.reminder || settings.batteryWarning }

/** Sets one inexact system alarm for the evening before the next ring and speaks up then. */
class EveningNotices(
    private val context: Context,
    private val engine: AlarmEngine,
    private val prefs: AppPrefs,
    private val state: KeyValue,
    private val scope: CoroutineScope,
) {
    private var watching: Job? = null

    /** Safe to call at any time; does nothing before the first unlock, when settings cannot be read. */
    fun start() {
        if (watching != null || !context.getSystemService(UserManager::class.java).isUserUnlocked) return
        watching = scope.launch {
            combine(engine.next, prefs.evening, ::Pair).collect { (next, settings) ->
                val alarms = context.getSystemService(AlarmManager::class.java)
                val at = eveningAt(next, settings)
                // Already evening: what is set may only be a little late, and speak() looks again.
                if (at == null) alarms.cancel(wakeUs())
                else if (at > System.currentTimeMillis()) alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, wakeUs())
            }
        }
    }

    /** The user opened the app or solved a mission: reminders are welcome again. */
    fun noticed() {
        if (state.get(KEY_IGNORED) != null) state.put(KEY_IGNORED, null)
        context.getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID)
    }

    fun speak(done: () -> Unit) {
        if (!context.getSystemService(UserManager::class.java).isUserUnlocked) return done()
        scope.launch {
            val next = engine.next.value ?: return@launch
            val settings = prefs.evening.first()
            val left = next - System.currentTimeMillis()
            // Set for an alarm that has been moved since, or the phone slept until too late.
            if (left !in 60 * 60_000L..(settings.lead + 30) * 60_000L) return@launch
            val status = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = status?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = status?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            val battery = if (level < 0) 100 else level * 100 / scale
            val charging = (status?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0
            val ignored = state.get(KEY_IGNORED)?.toIntOrNull() ?: 0
            val notice = eveningNotice(settings, battery, charging, ignored, LocalTime.now().hour) ?: return@launch
            if (notice != EveningNotice.BATTERY) state.put(KEY_IGNORED, (ignored + 1).toString())
            show(notice, next, battery, left)
        }.invokeOnCompletion { done() }
    }

    private fun show(notice: EveningNotice, next: Long, battery: Int, left: Long) {
        val time = timeText(context, next)
        val sleep = durationText(context, left / 60_000)
        val (title, text) = when (notice) {
            EveningNotice.BATTERY -> context.getString(R.string.battery_title, battery) to context.getString(R.string.battery_text, time)
            EveningNotice.LAST_BEDTIME -> context.getString(R.string.bedtime_title, time) to context.getString(R.string.bedtime_last)
            EveningNotice.BEDTIME -> context.getString(R.string.bedtime_title, time) to
                context.getString(if (next / 86_400_000L % 2 == 0L) R.string.bedtime_text else R.string.bedtime_text_2, sleep)
        }
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val channel = if (notice == EveningNotice.BATTERY) WakeCoachApp.INFO_CHANNEL_ID else WakeCoachApp.BEDTIME_CHANNEL_ID
        context.getSystemService(NotificationManager::class.java).notify(
            NOTIFICATION_ID,
            NotificationCompat.Builder(context, channel)
                .setSmallIcon(R.drawable.ic_notification_alarm)
                .setColor(context.getColor(R.color.coral))
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(open)
                .setAutoCancel(true)
                .setTimeoutAfter(left) // over once the alarm rings
                .build()
        )
    }

    private fun wakeUs(): PendingIntent = PendingIntent.getBroadcast(
        context, 0, AlarmReceiver.eveningIntent(context),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private companion object {
        const val NOTIFICATION_ID = 7
        const val KEY_IGNORED = "bedtime_ignored"
    }
}
