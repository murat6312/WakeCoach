package com.mehmetmetintekin.gorevlialarm.scheduling

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.text.format.DateFormat
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.mehmetmetintekin.gorevlialarm.MainActivity
import com.mehmetmetintekin.gorevlialarm.R
import com.mehmetmetintekin.gorevlialarm.WakeCoachApp
import com.mehmetmetintekin.gorevlialarm.data.KeyValue
import com.mehmetmetintekin.gorevlialarm.ring.RingActivity
import com.mehmetmetintekin.gorevlialarm.ui.timeText
import java.util.Date

/** The real [Phone]: system alarms, the ringing service and notifications. */
class AndroidPhone(private val context: Context, private val state: KeyValue) : Phone {

    private val alarmManager = context.getSystemService(AlarmManager::class.java)
    private val notifications = context.getSystemService(NotificationManager::class.java)

    override fun register(kind: FireKind, alarmId: Int, at: Long) {
        val fire = fireIntent(kind, alarmId)
        try {
            if (kind == FireKind.WATCH) {
                // Not an alarm the user should see announced in the status bar. The "exact"
                // variant also carries the permission to start the ringing service.
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, fire)
            } else {
                alarmManager.setAlarmClock(AlarmManager.AlarmClockInfo(at, openAppIntent()), fire)
            }
        } catch (e: SecurityException) {
            // API 31-32 with SCHEDULE_EXACT_ALARM revoked: an inexact alarm still rings, and
            // ReliabilityChecker tells the user what to fix.
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, fire)
        }
    }

    override fun unregister(kind: FireKind, alarmId: Int) =
        alarmManager.cancel(fireIntent(kind, alarmId))

    override val isRinging: Boolean get() = AlarmRingService.ringingAlarmId != null

    override fun startRinging(alarmId: Int) {
        if (AlarmRingService.ringingAlarmId == alarmId) return
        try {
            ContextCompat.startForegroundService(context, Intent(context, AlarmRingService::class.java))
        } catch (e: IllegalStateException) {
            // Only without the exact-alarm permission (API 31-32): the system does not let us
            // start the sound from the background. The ring screen starts it once it opens.
            notifications.notify(FALLBACK_NOTIFICATION_ID, ringNotification(context, null, onScreen = false))
        }
    }

    override fun stopRinging() {
        context.stopService(Intent(context, AlarmRingService::class.java))
        notifications.cancel(FALLBACK_NOTIFICATION_ID)
        // Also when the service died earlier and nobody put the volume back.
        RingPlayer.giveVolumeBack(context, state)
    }

    override fun showMissed(plannedAt: Long, rang: Boolean) {
        notifications.notify(
            MISSED_NOTIFICATION_ID,
            infoNotification(
                title = context.getString(R.string.missed_alarm_title, timeText(plannedAt)),
                text = context.getString(if (rang) R.string.missed_alarm_unsolved else R.string.missed_alarm_silent),
            ).setAutoCancel(true).build()
        )
    }

    override fun showBreak(resumeAt: Long) {
        notifications.notify(
            BREAK_NOTIFICATION_ID,
            infoNotification(
                title = context.getString(R.string.break_title, timeText(resumeAt)),
                text = context.getString(R.string.break_text),
            ).setOngoing(true).setSilent(true).build()
        )
    }

    override fun hideBreak() = notifications.cancel(BREAK_NOTIFICATION_ID)

    override fun showSnooze(alarmId: Int, until: Long) {
        val up = PendingIntent.getActivity(
            context,
            SNOOZE_REQUEST_CODES + alarmId,
            RingActivity.upIntent(context, alarmId),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        notifications.notify(
            "snooze", alarmId,
            infoNotification(
                title = context.getString(R.string.snooze_title, timeText(until)),
                text = context.getString(R.string.snooze_text),
            ).setOngoing(true).setSilent(true).setContentIntent(up)
                .addAction(0, context.getString(R.string.snooze_solve_now), up).build()
        )
    }

    override fun hideSnooze(alarmId: Int) = notifications.cancel("snooze", alarmId)

    override fun askAwake(until: Long) {
        val yes = PendingIntent.getBroadcast(
            context, 0, AlarmReceiver.awakeIntent(context),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        notifications.notify(
            AWAKE_NOTIFICATION_ID,
            infoNotification(
                title = context.getString(R.string.awake_title),
                text = context.getString(R.string.awake_text, timeText(until)),
                channel = WakeCoachApp.CHECK_CHANNEL_ID,
            ).setPriority(NotificationCompat.PRIORITY_MAX).setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setOngoing(true).setOnlyAlertOnce(true).setContentIntent(yes)
                .addAction(0, context.getString(R.string.awake_yes), yes).build()
        )
    }

    override fun hideAwake() = notifications.cancel(AWAKE_NOTIFICATION_ID)

    private fun infoNotification(title: String, text: String, channel: String = WakeCoachApp.INFO_CHANNEL_ID) =
        NotificationCompat.Builder(context, channel)
            .setColor(context.getColor(R.color.coral))
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setSmallIcon(R.drawable.ic_notification_alarm)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openAppIntent())

    private fun timeText(at: Long): String = DateFormat.getTimeFormat(context).format(Date(at))

    private fun openAppIntent(): PendingIntent = PendingIntent.getActivity(
        context,
        0,
        Intent(context, MainActivity::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun fireIntent(kind: FireKind, alarmId: Int): PendingIntent = PendingIntent.getBroadcast(
        context,
        alarmId + kind.ordinal * REQUEST_CODES_PER_KIND,
        AlarmReceiver.intent(context, kind, alarmId),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    companion object {
        private const val REQUEST_CODES_PER_KIND = 1_000_000
        private const val MISSED_NOTIFICATION_ID = 2
        private const val FALLBACK_NOTIFICATION_ID = 3
        private const val BREAK_NOTIFICATION_ID = 4
        private const val AWAKE_NOTIFICATION_ID = 6
        /** Keeps these apart from the ring screen's own request code. */
        private const val SNOOZE_REQUEST_CODES = 500_000

        /**
         * The notification of a ringing alarm. While the ring screen is in front it moves to a
         * quiet channel, so no banner covers the mission.
         */
        fun ringNotification(context: Context, label: String?, onScreen: Boolean): Notification {
            val ringScreen = PendingIntent.getActivity(
                context,
                0,
                RingActivity.intent(context),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val channel = if (onScreen) WakeCoachApp.QUIET_CHANNEL_ID else WakeCoachApp.ALARM_CHANNEL_ID
            return NotificationCompat.Builder(context, channel)
                .setSmallIcon(R.drawable.ic_notification_alarm)
                .setColor(context.getColor(R.color.coral))
                .setContentTitle(context.getString(R.string.ring_notification_title))
                .setContentText(label?.takeIf { it.isNotBlank() } ?: context.getString(R.string.ring_notification_text))
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setOngoing(true)
                .setContentIntent(ringScreen)
                .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
                .apply {
                    if (!onScreen) setPriority(NotificationCompat.PRIORITY_MAX).setFullScreenIntent(ringScreen, true)
                }
                .build()
        }
    }
}
