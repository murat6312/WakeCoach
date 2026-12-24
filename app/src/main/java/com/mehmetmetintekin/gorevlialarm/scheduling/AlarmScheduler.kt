package com.mehmetmetintekin.gorevlialarm.scheduling

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.mehmetmetintekin.gorevlialarm.MainActivity
import com.mehmetmetintekin.gorevlialarm.data.Alarm
import java.time.ZoneId

class AlarmScheduler(private val context: Context) {

    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    /**
     * API < 31: exact alarms need no permission. API 31-32: SCHEDULE_EXACT_ALARM (revocable).
     * API 33+: USE_EXACT_ALARM is granted at install for alarm apps, so this returns true.
     */
    fun canScheduleExact(): Boolean =
        Build.VERSION.SDK_INT < 31 || alarmManager.canScheduleExactAlarms()

    fun schedule(alarm: Alarm) {
        // Re-saving or toggling an alarm makes any pending snooze for it stale.
        alarmManager.cancel(firePendingIntent(alarm.id, alarm.id + SNOOZE_REQUEST_OFFSET))
        if (!alarm.enabled) {
            cancel(alarm.id)
            return
        }
        register(alarm)
    }

    /**
     * Registers every enabled alarm again. Safe to call any time: a registration replaces
     * the existing one for the same alarm, and pending snoozes are left alone.
     */
    fun scheduleAll(alarms: List<Alarm>) {
        alarms.filter { it.enabled }.forEach(::register)
    }

    private fun register(alarm: Alarm) {
        val triggerAtMillis = alarm.nextTriggerAt()
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
        scheduleAt(alarm.id, triggerAtMillis, requestCode = alarm.id)
    }

    fun scheduleSnooze(alarmId: Int) {
        scheduleAt(
            alarmId,
            System.currentTimeMillis() + SNOOZE_MINUTES * 60_000L,
            requestCode = alarmId + SNOOZE_REQUEST_OFFSET
        )
    }

    /** Fires a one-off test alarm shortly after onboarding so the user sees the app really rings. */
    fun scheduleTestAlarm(delaySeconds: Int = 15) {
        scheduleAt(
            TEST_ALARM_ID,
            System.currentTimeMillis() + delaySeconds * 1_000L,
            requestCode = TEST_ALARM_ID
        )
    }

    fun cancel(alarmId: Int) {
        alarmManager.cancel(firePendingIntent(alarmId, requestCode = alarmId))
        alarmManager.cancel(firePendingIntent(alarmId, requestCode = alarmId + SNOOZE_REQUEST_OFFSET))
    }

    private fun scheduleAt(alarmId: Int, triggerAtMillis: Long, requestCode: Int) {
        val fireIntent = firePendingIntent(alarmId, requestCode)
        val showIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        try {
            alarmManager.setAlarmClock(
                AlarmManager.AlarmClockInfo(triggerAtMillis, showIntent),
                fireIntent
            )
        } catch (e: SecurityException) {
            // API 31-32 with SCHEDULE_EXACT_ALARM revoked: degrade to an inexact allow-while-idle
            // alarm so we still ring, and let ReliabilityChecker surface the permission fix.
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, fireIntent)
        }
    }

    private fun firePendingIntent(alarmId: Int, requestCode: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            requestCode,
            AlarmReceiver.intent(context, alarmId),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    companion object {
        const val SNOOZE_MINUTES = 5
        const val TEST_ALARM_ID = -1000
        private const val SNOOZE_REQUEST_OFFSET = 1_000_000
    }
}
