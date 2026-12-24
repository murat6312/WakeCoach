package com.mehmetmetintekin.gorevlialarm.scheduling

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.mehmetmetintekin.gorevlialarm.R
import com.mehmetmetintekin.gorevlialarm.WakeCoachApp
import com.mehmetmetintekin.gorevlialarm.ring.RingActivity

class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val alarmId = intent.getIntExtra(EXTRA_ALARM_ID, Int.MIN_VALUE)
        if (alarmId == Int.MIN_VALUE) return
        try {
            // setAlarmClock() grants a foreground-service launch exemption at fire time.
            ContextCompat.startForegroundService(context, AlarmRingService.startIntent(context, alarmId))
        } catch (e: Exception) {
            // The inexact fallback path (API 31-32 with exact alarms revoked) carries no
            // FGS exemption. Fall back to a full-screen notification; RingActivity
            // restarts the ring service from the foreground once it opens.
            postFallbackNotification(context, alarmId)
        }
    }

    private fun postFallbackNotification(context: Context, alarmId: Int) {
        val fullScreenIntent = PendingIntent.getActivity(
            context,
            alarmId,
            RingActivity.intent(context, alarmId),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, WakeCoachApp.ALARM_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_alarm)
            .setContentTitle(context.getString(R.string.ring_notification_title))
            .setContentText(context.getString(R.string.ring_notification_text))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setOngoing(true)
            .setContentIntent(fullScreenIntent)
            .setFullScreenIntent(fullScreenIntent, true)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(FALLBACK_NOTIFICATION_ID, notification)
        }
    }

    companion object {
        const val EXTRA_ALARM_ID = "alarm_id"
        const val FALLBACK_NOTIFICATION_ID = 3

        fun intent(context: Context, alarmId: Int): Intent =
            Intent(context, AlarmReceiver::class.java).putExtra(EXTRA_ALARM_ID, alarmId)
    }
}
