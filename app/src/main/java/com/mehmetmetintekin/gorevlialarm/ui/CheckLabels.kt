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
        CheckId.DO_NOT_DISTURB -> if (ok) R.string.check_dnd else R.string.check_dnd_off
        CheckId.ALARM_VOLUME -> if (ok) R.string.check_volume else R.string.check_volume_off
        CheckId.BATTERY -> if (ok) R.string.check_battery else R.string.check_battery_off
        CheckId.PHONE_BRAND -> R.string.check_phone_brand
    }
}

/** What goes wrong, or what to do, when the check is not fine. */
@StringRes
fun checkAdvice(id: CheckId): Int = when (id) {
    CheckId.NOTIFICATIONS -> R.string.advice_notifications
    CheckId.FULL_SCREEN -> R.string.advice_full_screen
    CheckId.EXACT_ALARM -> R.string.advice_exact_alarm
    CheckId.DO_NOT_DISTURB -> R.string.advice_dnd
    CheckId.ALARM_VOLUME -> R.string.advice_volume
    CheckId.BATTERY -> R.string.advice_battery
    CheckId.PHONE_BRAND -> R.string.advice_phone_brand
}
