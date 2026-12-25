package com.mehmetmetintekin.gorevlialarm

import android.app.Notification
import android.app.NotificationManager
import android.os.ParcelFileDescriptor
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mehmetmetintekin.gorevlialarm.data.Alarm
import com.mehmetmetintekin.gorevlialarm.data.Evening
import com.mehmetmetintekin.gorevlialarm.scheduling.PATIENCE
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.ZonedDateTime
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** The coach speaks up on the evening before an alarm, and stops when nobody listens. */
@RunWith(AndroidJUnit4::class)
class EveningNoticeTest {

    private val app = ApplicationProvider.getApplicationContext<WakeCoachApp>()
    private val container = WakeCoachApp.container(app)
    private val notifications = app.getSystemService(NotificationManager::class.java)
    private val alarmsBefore = container.alarmStore.alarms.value
    private val settingsBefore = runBlocking { container.prefs.evening.first() }
    private val inTheMorning = ZonedDateTime.now().plusHours(8).let {
        Alarm(id = 4243, hour = it.hour, minute = it.minute, repeatDays = (1..7).toSet())
    }

    @Before
    fun anAlarmEightHoursFromNow() {
        if (android.os.Build.VERSION.SDK_INT >= 33) shell("pm grant ${app.packageName} android.permission.POST_NOTIFICATIONS")
        runBlocking { container.prefs.setEvening(Evening(reminder = true, lead = 8 * 60, batteryWarning = false)) }
        onMainThread {
            alarmsBefore.forEach { container.engine.delete(it.id) }
            container.engine.save(inTheMorning)
            container.evening.noticed()
        }
    }

    @After
    fun putEverythingBack() {
        shell("dumpsys battery reset")
        runBlocking { container.prefs.setEvening(settingsBefore) }
        onMainThread {
            container.evening.noticed()
            container.engine.delete(inTheMorning.id)
            alarmsBefore.forEach { container.engine.save(it) }
        }
    }

    @Test
    fun remindsOfBedtimeUntilNobodyReacts() {
        repeat(PATIENCE) { evening ->
            speak()
            assertNotNull("evening ${evening + 1}", waitFor { notice() })
            notifications.cancelAll()
            assertTrue(waitFor { true.takeIf { notice() == null } } == true)
        }
        speak()
        assertNull("nobody reacted $PATIENCE times", notice())

        onMainThread { container.evening.noticed() }
        speak()
        assertNotNull("the app was opened: welcome again", waitFor { notice() })
    }

    @Test
    fun warnsOfAnEmptyBatteryExceptAtNight() {
        runBlocking { container.prefs.setEvening(Evening(reminder = false, lead = 8 * 60, batteryWarning = true)) }
        shell("dumpsys battery unplug")
        shell("dumpsys battery set level 12")
        Thread.sleep(500)
        speak()
        val expected = if (ZonedDateTime.now().hour in 3..16) null else app.getString(R.string.battery_title, 12)
        assertEquals(expected, waitFor(2_000) { notice() }?.extras?.getString(Notification.EXTRA_TITLE))
    }

    private fun speak() {
        val said = CountDownLatch(1)
        onMainThread { container.evening.speak(said::countDown) }
        assertTrue(said.await(5, TimeUnit.SECONDS))
    }

    private fun notice(): Notification? = notifications.activeNotifications.firstOrNull { it.id == 7 }?.notification

    private fun shell(command: String) {
        val out = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
        ParcelFileDescriptor.AutoCloseInputStream(out).use { it.readBytes() }
    }
}
