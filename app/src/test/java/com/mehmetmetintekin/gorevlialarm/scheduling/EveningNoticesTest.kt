package com.mehmetmetintekin.gorevlialarm.scheduling

import com.mehmetmetintekin.gorevlialarm.data.Evening
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EveningNoticesTest {

    private val onlyBattery = Evening(reminder = false, lead = 8 * 60, batteryWarning = true)
    private val both = onlyBattery.copy(reminder = true)

    private fun notice(settings: Evening, battery: Int = 80, charging: Boolean = false, ignored: Int = 0, hour: Int = 23) =
        eveningNotice(settings, battery, charging, ignored, hour)

    @Test
    fun saysNothingUnlessAskedTo() {
        assertNull(notice(onlyBattery))
        assertNull(notice(onlyBattery.copy(batteryWarning = false), battery = 3))
    }

    @Test
    fun anEmptyBatteryComesFirst() {
        assertEquals(EveningNotice.BATTERY, notice(onlyBattery, battery = 20))
        assertEquals(EveningNotice.BATTERY, notice(both, battery = 5))
        assertEquals("on the charger there is nothing to warn about", EveningNotice.BEDTIME, notice(both, battery = 5, charging = true))
        assertNull(notice(onlyBattery, battery = 21))
        assertEquals("a warning is not a reminder: it never gives up", EveningNotice.BATTERY, notice(both, battery = 5, ignored = 9))
    }

    @Test
    fun anAlarmAtNoonDoesNotWakeAnyoneAtFive() {
        assertNull(notice(onlyBattery, battery = 5, hour = 5))
        assertEquals("whoever sleeps by day has asked for the reminder", EveningNotice.BEDTIME, notice(both, battery = 5, hour = 5))
        assertEquals("going to bed late", EveningNotice.BATTERY, notice(onlyBattery, battery = 5, hour = 1))
    }

    @Test
    fun theThirdReminderNobodyReactsToIsTheLast() {
        assertEquals(EveningNotice.BEDTIME, notice(both, ignored = 0))
        assertEquals(EveningNotice.BEDTIME, notice(both, ignored = 1))
        assertEquals(EveningNotice.LAST_BEDTIME, notice(both, ignored = 2))
        assertNull(notice(both, ignored = 3))
    }

    @Test
    fun theEveningBeginsBeforeTheAlarm() {
        val alarm = 1_800_000_000_000L
        assertEquals(alarm - 8 * 60 * 60_000L, eveningAt(alarm, both))
        assertNull("no alarm, no evening", eveningAt(null, both))
        assertNull(eveningAt(alarm, onlyBattery.copy(batteryWarning = false)))
    }
}
