package com.mehmetmetintekin.gorevlialarm

import android.content.Intent
import android.os.Bundle
import android.provider.AlarmClock
import android.widget.Toast
import androidx.activity.ComponentActivity
import com.mehmetmetintekin.gorevlialarm.data.Alarm
import com.mehmetmetintekin.gorevlialarm.ui.durationText
import com.mehmetmetintekin.gorevlialarm.ui.timeText
import java.time.Duration
import java.time.ZonedDateTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/**
 * "Hey, set an alarm for seven": voice assistants and other apps ask through Android's own
 * alarm intents. Shows nothing itself. Turning an alarm off or snoozing it is not offered:
 * that would be a way around the mission.
 */
class SetAlarmActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val openApp = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        if (intent.action == AlarmClock.ACTION_SET_ALARM) {
            val container = WakeCoachApp.container(this)
            // A tiny local file, and this window must be gone before it would be shown.
            val defaults = runBlocking { container.prefs.defaults.first() }
            val wanted = requestedAlarm(intent, defaults)
            if (wanted == null) {
                startActivity(openApp.putExtra(MainActivity.EXTRA_NEW_ALARM, true))
            } else {
                val same = container.alarmStore.alarms.value.find {
                    it.hour == wanted.hour && it.minute == wanted.minute && it.repeatDays == wanted.repeatDays && it.label == wanted.label
                }
                val alarm = container.engine.save(same?.copy(enabled = true, skipDay = null) ?: wanted.copy(id = container.alarmStore.nextId()))
                alarm.nextTriggerAt()?.let { at ->
                    val left = (Duration.between(ZonedDateTime.now(), at).seconds + 59) / 60
                    Toast.makeText(this, getString(R.string.alarm_set, timeText(this, alarm), durationText(this, left)), Toast.LENGTH_LONG).show()
                }
                if (!intent.getBooleanExtra(AlarmClock.EXTRA_SKIP_UI, false)) startActivity(openApp)
            }
        } else {
            startActivity(openApp)
        }
        finish()
    }
}

/** Another app wrote this intent, so nothing in it is taken on trust. Null: let the user choose. */
fun requestedAlarm(intent: Intent, defaults: Alarm): Alarm? {
    val hour = intent.getIntExtra(AlarmClock.EXTRA_HOUR, -1)
    val minute = intent.getIntExtra(AlarmClock.EXTRA_MINUTES, 0)
    if (hour !in 0..23 || minute !in 0..59) return null
    // Calendar counts from Sunday = 1, java.time from Monday = 1.
    val days = runCatching { intent.getIntegerArrayListExtra(AlarmClock.EXTRA_DAYS) }.getOrNull().orEmpty()
        .filterNotNull().filter { it in 1..7 }.map { (it + 5) % 7 + 1 }.toSet()
    return defaults.copy(
        hour = hour,
        minute = minute,
        repeatDays = days,
        label = intent.getStringExtra(AlarmClock.EXTRA_MESSAGE).orEmpty().replace('\n', ' ').trim().take(40),
        vibrate = intent.getBooleanExtra(AlarmClock.EXTRA_VIBRATE, defaults.vibrate),
    )
}
