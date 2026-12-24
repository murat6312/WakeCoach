package com.mehmetmetintekin.gorevlialarm.scheduling

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.mehmetmetintekin.gorevlialarm.WakeCoachApp

/**
 * Re-registers all alarms after reboot (including BEFORE first unlock, via
 * LOCKED_BOOT_COMPLETED + the device-protected-storage mirror), app update,
 * clock/timezone changes, and exact-alarm permission re-grants on API 31-32.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in HANDLED_ACTIONS) return
        val container = WakeCoachApp.container(context)
        // The DPS mirror is synchronous, readable pre-unlock, and write-through —
        // no coroutine needed, and a failure must never crash a boot broadcast.
        runCatching {
            container.alarmScheduler.scheduleAll(container.alarmRepository.directBootCache.load())
        }
    }

    private companion object {
        val HANDLED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
        )
    }
}
