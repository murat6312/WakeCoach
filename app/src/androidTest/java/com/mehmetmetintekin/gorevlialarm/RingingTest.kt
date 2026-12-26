package com.mehmetmetintekin.gorevlialarm

import android.app.Activity
import android.app.UiAutomation
import android.content.Intent
import android.media.AudioManager
import android.os.Build
import android.view.KeyEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import com.mehmetmetintekin.gorevlialarm.data.Alarm
import com.mehmetmetintekin.gorevlialarm.ring.RingActivity
import com.mehmetmetintekin.gorevlialarm.scheduling.AlarmRingService
import com.mehmetmetintekin.gorevlialarm.scheduling.Outcome
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.BeforeClass
import org.junit.Test
import org.junit.runner.RunWith
import java.time.ZonedDateTime

/** A real system alarm on a real (emulated) phone, from the first sound to the last. */
@RunWith(AndroidJUnit4::class)
class RingingTest {

    companion object {
        @BeforeClass
        @JvmStatic
        fun sameTimeZoneThroughout() = keepTheTimeZone()
    }

    private val app = ApplicationProvider.getApplicationContext<WakeCoachApp>()
    private val container = WakeCoachApp.container(app)
    private val audio = app.getSystemService(AudioManager::class.java)
    private val automation: UiAutomation = InstrumentationRegistry.getInstrumentation().uiAutomation
    private val maxVolume = audio.getStreamMaxVolume(AudioManager.STREAM_ALARM)

    // A one-time alarm that was due a minute ago, as when the phone was restarting: the engine
    // rings it within seconds, through a real system alarm.
    private val alarm = ZonedDateTime.now().minusMinutes(1).let {
        Alarm(id = 4243, hour = it.hour, minute = it.minute, day = it.toLocalDate().toEpochDay())
    }

    @Before
    fun ring() {
        shell("input keyevent KEYCODE_WAKEUP")
        shell("wm dismiss-keyguard")
        if (Build.VERSION.SDK_INT >= 33) shell("pm grant ${app.packageName} android.permission.POST_NOTIFICATIONS")
        audio.setStreamVolume(AudioManager.STREAM_ALARM, 3, 0)
        startAlarm()
        assertNotNull("the ring screen did not open", waitFor(10_000) { front<RingActivity>() })
    }

    private fun startAlarm() {
        onMainThread {
            container.alarmStore.save(container.alarmStore.alarms.value.filterNot { it.id == alarm.id } + alarm)
            container.engine.restore()
        }
        assertNotNull("the alarm did not ring", waitFor(10_000) { AlarmRingService.ringingAlarmId })
    }

    @After
    fun silence() = onMainThread {
        container.engine.solved()
        container.engine.wakeUpSeen()
        container.engine.delete(alarm.id)
    }

    @Test
    fun openingTheAppWhileItRingsShowsTheMission() {
        automation.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME)
        assertNotNull(waitFor { if (front<RingActivity>() == null) Unit else null })
        Thread.sleep(1_000)
        app.startActivity(Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        assertNotNull("the app opened without the mission", waitFor(10_000) { front<RingActivity>() })
    }

    @Test
    fun theVolumeCannotBeTurnedDownAndIsGivenBackAfterwards() {
        assertEquals(maxVolume, waitForVolume(maxVolume))
        repeat(20) { key(KeyEvent.KEYCODE_VOLUME_DOWN) }
        assertEquals("the side keys got through", maxVolume, audio.getStreamVolume(AudioManager.STREAM_ALARM))
        // The slider of the volume panel does not pass through our screen.
        audio.setStreamVolume(AudioManager.STREAM_ALARM, 1, 0)
        assertEquals("it stayed quiet", maxVolume, waitForVolume(maxVolume))
        onMainThread { container.engine.solved() }
        assertEquals("the user's own volume did not come back", 3, waitForVolume(3))
    }

    /** In total silence the phone reports the alarm volume as 0, whatever the user chose. */
    @Test
    fun totalSilenceDoesNotCostTheUserTheirOwnVolume() {
        assumeTrue(Build.VERSION.SDK_INT >= 30)
        onMainThread { container.engine.solved() }
        assertEquals(3, waitForVolume(3))
        shell("cmd notification set_dnd none")
        try {
            startAlarm()
            Thread.sleep(3_000)
        } finally {
            shell("cmd notification set_dnd off") // it ends while the alarm is still ringing
        }
        assertEquals("loud once it may be heard", maxVolume, waitForVolume(maxVolume))
        onMainThread { container.engine.solved() }
        assertEquals("the user's own volume did not come back", 3, waitForVolume(3))
    }

    /**
     * Up to Android 13 all apps share one queue for background broadcasts. After a restart or a new
     * time zone it is full of other apps' work, and an alarm in it rings late.
     */
    @Test
    fun aBusyPhoneDoesNotHoldUpTheAlarm() {
        onMainThread { container.engine.solved() }
        val slow = InstrumentationRegistry.getInstrumentation().context.packageName
        app.sendBroadcast(Intent().setClassName(slow, SlowReceiver::class.java.name))
        startAlarm()
    }

    @Test
    fun turningThePhoneKeepsTheMission() {
        val before = waitFor { problemOnScreen() }
        assertNotNull("no problem on the screen", before)
        try {
            automation.setRotation(UiAutomation.ROTATION_FREEZE_90)
            Thread.sleep(3_000)
            assertEquals(before, waitFor { problemOnScreen() })
        } finally {
            automation.setRotation(UiAutomation.ROTATION_FREEZE_0)
        }
    }

    @Test
    fun vibrationIsMarkedAsAnAlarm() {
        assumeTrue(Build.VERSION.SDK_INT >= 33)
        val vibrating = waitFor {
            shell("dumpsys vibrator_manager").lines()
                .firstOrNull { app.packageName in it && "mUsage=" in it }
        }
        assertNotNull(vibrating)
        assertTrue(vibrating, "mUsage=ALARM" in vibrating!!)
    }

    @Test
    fun solvingEndsItAndIsRemembered() {
        onMainThread { container.engine.solved() }
        assertNotNull(waitFor { if (AlarmRingService.ringingAlarmId == null) Unit else null })
        assertNotNull("nobody said well done", front<RingActivity>())
        onMainThread { container.engine.wakeUpSeen() }
        assertNotNull("the ring screen stayed", waitFor { if (front<RingActivity>() == null) Unit else null })
        val record = container.engine.history.value.first()
        assertEquals(alarm.id, record.alarmId)
        assertEquals(Outcome.SOLVED, record.outcome)
        assertNull(container.engine.session.value)
    }

    private fun problemOnScreen(): String? {
        // Compose does not answer findAccessibilityNodeInfosByText, so walk the tree.
        fun find(node: AccessibilityNodeInfo): String? =
            node.text?.toString()?.takeIf { it.endsWith("= ?") }
                ?: (0 until node.childCount).firstNotNullOfOrNull { i -> node.getChild(i)?.let(::find) }
        return automation.rootInActiveWindow?.let(::find)
    }

    private fun waitForVolume(expected: Int): Int {
        waitFor(4_000) { if (audio.getStreamVolume(AudioManager.STREAM_ALARM) == expected) Unit else null }
        return audio.getStreamVolume(AudioManager.STREAM_ALARM)
    }

    private fun key(code: Int) = shell("input keyevent $code")

    private inline fun <reified T : Activity> front(): T? {
        var found: T? = null
        onMainThread {
            found = ActivityLifecycleMonitorRegistry.getInstance()
                .getActivitiesInStage(Stage.RESUMED).filterIsInstance<T>().firstOrNull()
        }
        return found
    }
}
