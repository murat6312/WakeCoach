package com.mehmetmetintekin.gorevlialarm.scheduling

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import com.mehmetmetintekin.gorevlialarm.WakeCoachApp

/** The system alarm went off: hand over to the engine. */
class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_AWAKE) return WakeCoachApp.container(context).engine.awake()
        if (intent.action == ACTION_EVENING) return goAsync().let { WakeCoachApp.container(context).evening.speak(it::finish) }
        val alarmId = intent.getIntExtra(EXTRA_ALARM_ID, Int.MIN_VALUE)
        if (alarmId == Int.MIN_VALUE) return
        // The system only stays awake until this method returns; the service takes over after.
        context.getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "wakecoach:fire")
            .acquire(10_000L)
        val kind = FireKind.entries.getOrElse(intent.getIntExtra(EXTRA_KIND, 0)) { FireKind.MAIN }
        WakeCoachApp.container(context).engine.fire(kind, alarmId)
    }

    companion object {
        private const val EXTRA_ALARM_ID = "alarm_id"
        private const val EXTRA_KIND = "kind"
        private const val ACTION_AWAKE = "com.mehmetmetintekin.gorevlialarm.AWAKE"
        private const val ACTION_EVENING = "com.mehmetmetintekin.gorevlialarm.EVENING"

        /** "Yes, I am still awake." */
        fun awakeIntent(context: Context): Intent = Intent(context, AlarmReceiver::class.java).setAction(ACTION_AWAKE)

        fun eveningIntent(context: Context): Intent = Intent(context, AlarmReceiver::class.java).setAction(ACTION_EVENING)

        fun intent(context: Context, kind: FireKind, alarmId: Int): Intent =
            Intent(context, AlarmReceiver::class.java)
                .putExtra(EXTRA_ALARM_ID, alarmId)
                .putExtra(EXTRA_KIND, kind.ordinal)
    }
}
