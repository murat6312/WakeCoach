package com.mehmetmetintekin.gorevlialarm.reliability

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import com.mehmetmetintekin.gorevlialarm.WakeCoachApp
import com.mehmetmetintekin.gorevlialarm.data.Alarm

enum class CheckId {
    NOTIFICATIONS, FULL_SCREEN, EXACT_ALARM, DO_NOT_DISTURB, ALARM_VOLUME, BATTERY, PHONE_BRAND
}

enum class CheckStatus {
    OK,
    /** The alarm rings late, or without its screen, until this is fixed. */
    BLOCKING,
    /** The alarm rings, but may go unheard. */
    WARNING,
    /** Worth doing; the alarm rings without it too. */
    RECOMMENDED,
    /** The phone does not tell us the answer, so this is never shown as fine. */
    CHECK_YOURSELF,
}

data class ReliabilityCheck(val id: CheckId, val status: CheckStatus)

/** What the phone says about itself, kept apart from the rules so that these can be tested. */
data class PhoneState(
    val notifications: Boolean,
    val fullScreen: Boolean,
    val exactAlarm: Boolean,
    val alarmsSilenced: Boolean,
    val alarmVolume: Int,
    val alarmVolumeMax: Int,
    val batteryUnrestricted: Boolean,
    val brand: PhoneBrand?,
)

fun reliabilityChecks(phone: PhoneState, alarms: List<Alarm>): List<ReliabilityCheck> {
    fun check(id: CheckId, ok: Boolean, otherwise: CheckStatus) =
        ReliabilityCheck(id, if (ok) CheckStatus.OK else otherwise)

    // An alarm with "maximum volume" raises the volume by itself.
    val phoneVolumeMatters = alarms.any { it.enabled && !it.maxVolume }
    val tooQuiet = phoneVolumeMatters && phone.alarmVolume * 3 <= phone.alarmVolumeMax
    return listOfNotNull(
        check(CheckId.NOTIFICATIONS, phone.notifications, CheckStatus.BLOCKING),
        check(CheckId.FULL_SCREEN, phone.fullScreen, CheckStatus.BLOCKING),
        check(CheckId.EXACT_ALARM, phone.exactAlarm, CheckStatus.BLOCKING),
        check(CheckId.DO_NOT_DISTURB, !phone.alarmsSilenced, CheckStatus.WARNING),
        check(CheckId.ALARM_VOLUME, !tooQuiet, CheckStatus.WARNING),
        check(CheckId.BATTERY, phone.batteryUnrestricted, CheckStatus.RECOMMENDED),
        phone.brand?.let { ReliabilityCheck(CheckId.PHONE_BRAND, CheckStatus.CHECK_YOURSELF) },
    )
}

/** The one thing worth a banner over the alarm list, or null. Recommendations never nag there. */
fun bannerCheck(checks: List<ReliabilityCheck>, alarms: List<Alarm>): ReliabilityCheck? =
    checks.firstOrNull { it.status == CheckStatus.BLOCKING }
        ?: checks.firstOrNull { it.status == CheckStatus.WARNING }
            .takeIf { alarms.any(Alarm::enabled) }

/** @param priorityCategories what "priority only" lets through; null when the phone hides it. */
fun alarmsSilenced(interruptionFilter: Int, priorityCategories: Int?): Boolean =
    when (interruptionFilter) {
        NotificationManager.INTERRUPTION_FILTER_NONE -> true
        NotificationManager.INTERRUPTION_FILTER_PRIORITY ->
            priorityCategories != null &&
                priorityCategories and NotificationManager.Policy.PRIORITY_CATEGORY_ALARMS == 0
        else -> false
    }

/** Reads the settings that decide "will the alarm really ring?" and opens the right pages. */
class ReliabilityChecker(private val context: Context) {

    val brand: PhoneBrand? = phoneBrandOf(Build.MANUFACTURER, Build.BRAND)

    private val notificationManager = context.getSystemService(NotificationManager::class.java)

    fun runChecks(alarms: List<Alarm>): List<ReliabilityCheck> {
        val audio = context.getSystemService(AudioManager::class.java)
        return reliabilityChecks(
            PhoneState(
                notifications = notificationsEnabled(),
                fullScreen = Build.VERSION.SDK_INT < 34 ||
                    notificationManager.canUseFullScreenIntent(),
                exactAlarm = Build.VERSION.SDK_INT < 31 ||
                    context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms(),
                alarmsSilenced = alarmsSilenced(
                    notificationManager.currentInterruptionFilter,
                    if (Build.VERSION.SDK_INT >= 30) {
                        notificationManager.consolidatedNotificationPolicy.priorityCategories
                    } else {
                        null
                    },
                ),
                alarmVolume = audio.getStreamVolume(AudioManager.STREAM_ALARM),
                alarmVolumeMax = audio.getStreamMaxVolume(AudioManager.STREAM_ALARM),
                batteryUnrestricted = context.getSystemService(PowerManager::class.java)
                    .isIgnoringBatteryOptimizations(context.packageName),
                brand = brand,
            ),
            alarms,
        )
    }

    /** Opens the page for [id]; the app's own settings page when the phone lacks that one. */
    fun openSettings(id: CheckId) {
        val packageUri = Uri.parse("package:${context.packageName}")
        val appPage = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri)
        val page = when (id) {
            CheckId.NOTIFICATIONS -> Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            CheckId.FULL_SCREEN -> if (Build.VERSION.SDK_INT >= 34) {
                Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, packageUri)
            } else {
                appPage
            }
            CheckId.EXACT_ALARM -> if (Build.VERSION.SDK_INT >= 31) {
                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, packageUri)
            } else {
                appPage
            }
            CheckId.DO_NOT_DISTURB -> Intent(Settings.ACTION_ZEN_MODE_PRIORITY_SETTINGS)
            CheckId.ALARM_VOLUME -> Intent(Settings.ACTION_SOUND_SETTINGS)
            // The general list: Play lets only a few kinds of app ask for the exemption directly.
            CheckId.BATTERY -> Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            CheckId.PHONE_BRAND -> appPage
        }
        listOf(page, appPage).any {
            runCatching {
                context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }.isSuccess
        }
    }

    private fun notificationsEnabled(): Boolean {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        // A blocked or downgraded alarm channel suppresses the full-screen wall even
        // when app-level notifications look fine.
        val channel = notificationManager.getNotificationChannel(WakeCoachApp.ALARM_CHANNEL_ID)
            ?: return true // channel not created yet (first launch)
        return channel.importance >= NotificationManager.IMPORTANCE_HIGH
    }
}
