package com.mehmetmetintekin.gorevlialarm

import android.content.Intent
import android.provider.AlarmClock
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mehmetmetintekin.gorevlialarm.data.Alarm
import com.mehmetmetintekin.gorevlialarm.data.MissionType
import com.mehmetmetintekin.gorevlialarm.reliability.PhoneBrand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Calendar

/** What other apps and voice assistants ask for, and resources that must fit together. */
@RunWith(AndroidJUnit4::class)
class SetAlarmTest {

    private val app = ApplicationProvider.getApplicationContext<WakeCoachApp>()
    private val defaults = Alarm(id = 0, hour = 7, minute = 0, mission = MissionType.TYPING, vibrate = true)

    private fun ask(change: Intent.() -> Unit) = requestedAlarm(Intent(AlarmClock.ACTION_SET_ALARM).apply(change), defaults)

    @Test
    fun aFullRequestBecomesAnAlarmWithTheUsersOwnDefaults() {
        val alarm = ask {
            putExtra(AlarmClock.EXTRA_HOUR, 6)
            putExtra(AlarmClock.EXTRA_MINUTES, 45)
            putExtra(AlarmClock.EXTRA_MESSAGE, " Gym\nbag ")
            putExtra(AlarmClock.EXTRA_VIBRATE, false)
            putIntegerArrayListExtra(AlarmClock.EXTRA_DAYS, arrayListOf(Calendar.MONDAY, Calendar.SUNDAY))
        }!!
        assertEquals(listOf(6, 45), listOf(alarm.hour, alarm.minute))
        assertEquals("Gym bag", alarm.label)
        assertEquals(setOf(1, 7), alarm.repeatDays)
        assertEquals(false, alarm.vibrate)
        assertEquals(MissionType.TYPING, alarm.mission)
    }

    @Test
    fun nonsenseIsNotTakenOnTrust() {
        assertNull("no time at all", ask {})
        assertNull(ask { putExtra(AlarmClock.EXTRA_HOUR, 24) })
        assertNull(ask { putExtra(AlarmClock.EXTRA_HOUR, 7).putExtra(AlarmClock.EXTRA_MINUTES, 60) })
        assertNull(ask { putExtra(AlarmClock.EXTRA_HOUR, "7") })
        val odd = ask {
            putExtra(AlarmClock.EXTRA_HOUR, 7)
            putExtra(AlarmClock.EXTRA_DAYS, "every day")
            putExtra(AlarmClock.EXTRA_MESSAGE, "x".repeat(5_000))
        }!!
        assertEquals(emptySet<Int>(), odd.repeatDays)
        assertEquals(40, odd.label.length)
        val days = ask {
            putExtra(AlarmClock.EXTRA_HOUR, 7)
            putIntegerArrayListExtra(AlarmClock.EXTRA_DAYS, arrayListOf(0, 9, -3, Calendar.SATURDAY))
        }!!
        assertEquals(setOf(6), days.repeatDays)
    }

    @Test
    fun theSystemFindsUsForSettingAnAlarm() {
        for (action in listOf(AlarmClock.ACTION_SET_ALARM, AlarmClock.ACTION_SHOW_ALARMS)) {
            assertNotNull(action, app.packageManager.resolveActivity(Intent(action).setPackage(app.packageName), 0))
        }
    }

    @Test
    fun everyStepOfTheGuideHasItsPicture() {
        for (brand in PhoneBrand.entries) {
            assertEquals(brand.title, app.resources.getStringArray(brand.steps).size, brand.pictures.size)
        }
        for (text in listOf(R.array.privacy_text, R.array.terms_text)) {
            assertEquals("a heading without its paragraph", 0, app.resources.getStringArray(text).size % 2)
        }
    }
}
