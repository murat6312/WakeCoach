package com.mehmetmetintekin.gorevlialarm

import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import com.mehmetmetintekin.gorevlialarm.data.AlarmRepository
import com.mehmetmetintekin.gorevlialarm.data.PremiumGate
import com.mehmetmetintekin.gorevlialarm.scheduling.AlarmScheduler

class AppContainer(context: Context) {
    val alarmRepository = AlarmRepository(context)
    val alarmScheduler = AlarmScheduler(context)
    val premiumGate = PremiumGate(alarmRepository)
}

class WakeCoachApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(applicationContext)
        createAlarmChannel()
    }

    private fun createAlarmChannel() {
        val channel = NotificationChannel(
            ALARM_CHANNEL_ID,
            getString(R.string.alarm_channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = getString(R.string.alarm_channel_description)
            // Sound and vibration come from AlarmRingService, not the notification.
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    companion object {
        const val ALARM_CHANNEL_ID = "wakecoach_alarm"

        fun container(context: Context): AppContainer =
            (context.applicationContext as WakeCoachApp).container
    }
}
