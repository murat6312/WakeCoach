package com.mehmetmetintekin.gorevlialarm

import android.app.AlarmManager
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mehmetmetintekin.gorevlialarm.data.Alarm
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * An alarm the list shows as "on" must really be registered with the system. A force stop,
 * an OEM "deep sleep" list or a backup restored onto a new phone drops the registrations
 * while the saved list still says "on"; opening the app has to register them again.
 */
@RunWith(AndroidJUnit4::class)
class AlarmRegistrationTest {

    private val app = ApplicationProvider.getApplicationContext<WakeCoachApp>()
    private val container = WakeCoachApp.container(app)
    private val alarmManager = app.getSystemService(AlarmManager::class.java)

    // Every day, six hours from now: far enough away that it never rings during the test.
    private val alarm = LocalDateTime.now().plusHours(6).let {
        Alarm(id = 4242, hour = it.hour, minute = it.minute, repeatDays = (1..7).toSet())
    }

    @Before
    fun saveAlarmThatTheSystemForgot() = runBlocking {
        container.alarmRepository.upsert(alarm)
        // What a force stop or a restore leaves behind: saved as "on", registered nowhere.
        container.alarmRepository.getAlarms().forEach { container.alarmScheduler.cancel(it.id) }
        assertNull("precondition: none of our alarms is registered", ourNextAlarmClock())
    }

    @After
    fun removeAlarm() = runBlocking {
        container.alarmRepository.delete(alarm.id)
        container.alarmScheduler.cancel(alarm.id)
    }

    @Test
    fun openingTheAppRegistersEveryEnabledAlarm() {
        val expected = runBlocking { container.alarmRepository.getAlarms() }
            .filter { it.enabled }
            .minOf { it.nextTriggerAt().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() }

        ActivityScenario.launch(MainActivity::class.java).use {
            val registered = waitFor { ourNextAlarmClock() }
            assertNotNull("opening the app did not register the enabled alarms", registered)
            assertEquals(expected, registered!!.triggerTime)
        }
    }

    private fun ourNextAlarmClock(): AlarmManager.AlarmClockInfo? =
        alarmManager.nextAlarmClock?.takeIf { it.showIntent?.creatorPackage == app.packageName }

    private fun <T : Any> waitFor(timeoutMs: Long = 5_000, probe: () -> T?): T? {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            probe()?.let { return it }
            Thread.sleep(100)
        }
        return probe()
    }
}
