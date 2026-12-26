package com.mehmetmetintekin.gorevlialarm

import android.app.AlarmManager
import android.content.Intent
import android.os.ParcelFileDescriptor
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mehmetmetintekin.gorevlialarm.data.Alarm
import com.mehmetmetintekin.gorevlialarm.scheduling.AndroidPhone
import com.mehmetmetintekin.gorevlialarm.scheduling.BootReceiver
import com.mehmetmetintekin.gorevlialarm.scheduling.FireKind
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.BeforeClass
import org.junit.Test
import org.junit.runner.RunWith
import java.time.ZonedDateTime

/**
 * An alarm the list shows as "on" must really be registered with the system. A force stop,
 * an OEM "deep sleep" list or a backup restored onto a new phone drops the registrations
 * while the saved list still says "on"; opening the app or restarting the phone has to
 * register them again.
 */
@RunWith(AndroidJUnit4::class)
class AlarmRegistrationTest {

    companion object {
        @BeforeClass
        @JvmStatic
        fun steady() = steadyPhone()
    }

    private val app = ApplicationProvider.getApplicationContext<WakeCoachApp>()
    private val container = WakeCoachApp.container(app)
    private val phone = AndroidPhone(app, container.engineState)
    private val alarmManager = app.getSystemService(AlarmManager::class.java)
    private val alarmsBefore = container.alarmStore.alarms.value

    // Every day, six hours from now: far enough away that it never rings during the test.
    private val alarm = ZonedDateTime.now().plusHours(6).let {
        Alarm(id = 4242, hour = it.hour, minute = it.minute, repeatDays = (1..7).toSet())
    }

    @Before
    fun saveAlarmThatTheSystemForgot() = onMainThread {
        alarmsBefore.forEach { container.engine.delete(it.id) }
        container.engine.save(alarm)
        // What a force stop or a restore leaves behind: saved as "on", registered nowhere.
        phone.unregister(FireKind.MAIN, alarm.id)
        assertNull("precondition: none of our alarms is registered", ourNextAlarmClock())
    }

    @After
    fun putTheListBack() = onMainThread {
        container.engine.delete(alarm.id)
        alarmsBefore.forEach { container.engine.save(it) }
    }

    @Test
    fun openingTheAppRegistersEveryEnabledAlarm() {
        ActivityScenario.launch(MainActivity::class.java).use {
            val registered = waitFor { ourNextAlarmClock() }
            assertNotNull("opening the app did not register the enabled alarms", registered)
            assertEquals(alarm.nextTriggerAt()!!.toInstant().toEpochMilli(), registered!!.triggerTime)
        }
    }

    @Test
    fun restartingThePhoneRegistersEveryEnabledAlarm() {
        onMainThread { BootReceiver().onReceive(app, Intent(Intent.ACTION_LOCKED_BOOT_COMPLETED)) }
        assertEquals(alarm.nextTriggerAt()!!.toInstant().toEpochMilli(), waitFor { ourNextAlarmClock() }?.triggerTime)
    }

    private fun ourNextAlarmClock(): AlarmManager.AlarmClockInfo? =
        alarmManager.nextAlarmClock?.takeIf { it.showIntent?.creatorPackage == app.packageName }
}

/** Two phone settings the tests depend on. Call it before the first alarm is made. */
fun steadyPhone() {
    // A freshly started emulator moves itself to another time zone while the tests run; an alarm
    // made in the old one is then hours off.
    shell("settings put global auto_time_zone 0")
    // The coach never rests, and a test only goes on once the screen does: on a slow emulator never.
    shell("settings put global animator_duration_scale 0")
}

// Read to the end: closing the pipe early crashes the runner on Android 9.
fun shell(command: String): String =
    ParcelFileDescriptor.AutoCloseInputStream(InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command))
        .use { it.readBytes().decodeToString() }

fun onMainThread(block: () -> Unit) = InstrumentationRegistry.getInstrumentation().runOnMainSync(block)

fun <T : Any> waitFor(timeoutMs: Long = 5_000, probe: () -> T?): T? {
    val deadline = System.currentTimeMillis() + timeoutMs
    while (System.currentTimeMillis() < deadline) {
        probe()?.let { return it }
        Thread.sleep(100)
    }
    return probe()
}
