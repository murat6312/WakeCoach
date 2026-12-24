package com.mehmetmetintekin.gorevlialarm.ui

import androidx.annotation.StringRes
import com.mehmetmetintekin.gorevlialarm.R
import com.mehmetmetintekin.gorevlialarm.reliability.CheckId
import com.mehmetmetintekin.gorevlialarm.reliability.CheckStatus
import com.mehmetmetintekin.gorevlialarm.reliability.ReliabilityCheck

/** The line describes the current state, so a failing check never reads as "allowed". */
@StringRes
fun checkLabel(check: ReliabilityCheck): Int {
    val ok = check.status == CheckStatus.OK
    return when (check.id) {
        CheckId.NOTIFICATIONS -> if (ok) R.string.check_notifications else R.string.check_notifications_off
        CheckId.FULL_SCREEN -> if (ok) R.string.check_full_screen else R.string.check_full_screen_off
        CheckId.EXACT_ALARM -> if (ok) R.string.check_exact_alarm else R.string.check_exact_alarm_off
        CheckId.BATTERY -> if (ok) R.string.check_battery else R.string.check_battery_off
        CheckId.OEM_AUTOSTART -> R.string.check_oem_autostart
    }
}
