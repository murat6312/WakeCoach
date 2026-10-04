package com.murratek.wakecoach.ui

import androidx.annotation.StringRes
import com.murratek.wakecoach.R
import com.murratek.wakecoach.reliability.CheckId

@StringRes
fun checkLabel(id: CheckId): Int = when (id) {
    CheckId.NOTIFICATIONS -> R.string.check_notifications
    CheckId.FULL_SCREEN -> R.string.check_full_screen
    CheckId.EXACT_ALARM -> R.string.check_exact_alarm
    CheckId.BATTERY -> R.string.check_battery
    CheckId.OEM_AUTOSTART -> R.string.check_oem_autostart
}
