package com.mehmetmetintekin.gorevlialarm.reliability

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import com.mehmetmetintekin.gorevlialarm.WakeCoachApp

enum class CheckId { NOTIFICATIONS, FULL_SCREEN, EXACT_ALARM, BATTERY, OEM_AUTOSTART }

enum class CheckStatus {
    OK,
    /** Fixable through a settings screen we can open directly. */
    ACTION_NEEDED,
    /** OEM-specific (autostart lists etc.) — we can only guide the user. */
    MANUAL_CHECK,
}

data class ReliabilityCheck(val id: CheckId, val status: CheckStatus)

/** Central place for every "will the alarm actually ring?" precondition. */
class ReliabilityChecker(private val context: Context) {

    fun runChecks(): List<ReliabilityCheck> = listOf(
        ReliabilityCheck(CheckId.NOTIFICATIONS, okOrAction(notificationsEnabled())),
        ReliabilityCheck(CheckId.FULL_SCREEN, okOrAction(fullScreenAllowed())),
        ReliabilityCheck(CheckId.EXACT_ALARM, okOrAction(exactAlarmAllowed())),
        ReliabilityCheck(CheckId.BATTERY, okOrAction(batteryUnrestricted())),
        ReliabilityCheck(
            CheckId.OEM_AUTOSTART,
            if (isAggressiveOem()) CheckStatus.MANUAL_CHECK else CheckStatus.OK
        ),
    )

    fun hasBlockingIssue(): Boolean =
        runChecks().any { it.status == CheckStatus.ACTION_NEEDED }

    fun settingsIntent(id: CheckId): Intent {
        val packageUri = Uri.parse("package:${context.packageName}")
        return when (id) {
            CheckId.NOTIFICATIONS -> Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)

            CheckId.FULL_SCREEN ->
                if (Build.VERSION.SDK_INT >= 34) {
                    Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, packageUri)
                } else {
                    appDetailsIntent(packageUri)
                }

            CheckId.EXACT_ALARM ->
                if (Build.VERSION.SDK_INT >= 31) {
                    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, packageUri)
                } else {
                    appDetailsIntent(packageUri)
                }

            CheckId.BATTERY ->
                @Suppress("BatteryLife")
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, packageUri)

            CheckId.OEM_AUTOSTART -> appDetailsIntent(packageUri)
        }
    }

    private fun appDetailsIntent(packageUri: Uri): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri)

    private fun notificationsEnabled(): Boolean {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        // A blocked or downgraded alarm channel suppresses the full-screen wall even
        // when app-level notifications look fine.
        val channel = context.getSystemService(NotificationManager::class.java)
            .getNotificationChannel(WakeCoachApp.ALARM_CHANNEL_ID)
            ?: return true // channel not created yet (first launch)
        return channel.importance >= NotificationManager.IMPORTANCE_HIGH
    }

    private fun fullScreenAllowed(): Boolean =
        Build.VERSION.SDK_INT < 34 ||
            context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()

    private fun exactAlarmAllowed(): Boolean =
        Build.VERSION.SDK_INT < 31 ||
            context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    private fun batteryUnrestricted(): Boolean =
        context.getSystemService(PowerManager::class.java)
            .isIgnoringBatteryOptimizations(context.packageName)

    private fun isAggressiveOem(): Boolean =
        Build.MANUFACTURER.lowercase() in AGGRESSIVE_OEMS

    private fun okOrAction(ok: Boolean): CheckStatus =
        if (ok) CheckStatus.OK else CheckStatus.ACTION_NEEDED

    private companion object {
        val AGGRESSIVE_OEMS = setOf("xiaomi", "huawei", "honor", "oppo", "vivo", "oneplus", "meizu")
    }
}
