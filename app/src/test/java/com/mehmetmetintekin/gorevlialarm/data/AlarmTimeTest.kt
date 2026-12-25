package com.mehmetmetintekin.gorevlialarm.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/** "When does it ring next?" is the one calculation every other part trusts. */
class AlarmTimeTest {

    private val istanbul = ZoneId.of("Europe/Istanbul")
    private val berlin = ZoneId.of("Europe/Berlin")

    private fun at(zone: ZoneId, text: String): ZonedDateTime =
        java.time.LocalDateTime.parse(text).atZone(zone)

    private fun daily(hour: Int, minute: Int, days: Set<Int> = (1..7).toSet()) =
        Alarm(id = 1, hour = hour, minute = minute, repeatDays = days)

    @Test
    fun repeatingAlarmRingsLaterTodayOrTomorrow() {
        val alarm = daily(7, 0)
        assertEquals(at(istanbul, "2026-12-25T07:00"), alarm.nextTriggerAt(at(istanbul, "2026-12-25T06:59")))
        assertEquals(at(istanbul, "2026-12-26T07:00"), alarm.nextTriggerAt(at(istanbul, "2026-12-25T07:00")))
    }

    @Test
    fun repeatingAlarmPicksTheNextChosenDay() {
        // 25 December 2026 is a Friday (5).
        val weekdays = daily(7, 0, setOf(1, 2, 3, 4, 5))
        assertEquals(at(istanbul, "2026-12-28T07:00"), weekdays.nextTriggerAt(at(istanbul, "2026-12-25T08:00")))
        val fridays = daily(7, 0, setOf(5))
        assertEquals(at(istanbul, "2027-01-01T07:00"), fridays.nextTriggerAt(at(istanbul, "2026-12-25T07:00")))
    }

    @Test
    fun oneTimeAlarmBelongsToItsOwnDay() {
        val friday = Alarm(id = 1, hour = 7, minute = 0, day = LocalDate.parse("2026-12-25").toEpochDay())
        assertEquals(at(istanbul, "2026-12-25T07:00"), friday.nextTriggerAt(at(istanbul, "2026-12-24T23:00")))
        // Friday 07:00 has gone by: it must not slide to Saturday.
        assertNull(friday.nextTriggerAt(at(istanbul, "2026-12-25T07:30")))
    }

    @Test
    fun settingAOneTimeAlarmPicksItsDay() {
        val alarm = Alarm(id = 1, hour = 7, minute = 0)
        assertEquals(LocalDate.parse("2026-12-25").toEpochDay(), alarm.armed(at(istanbul, "2026-12-25T06:00")).day)
        assertEquals(LocalDate.parse("2026-12-26").toEpochDay(), alarm.armed(at(istanbul, "2026-12-25T07:00")).day)
        assertNull("a repeating alarm has no single day", daily(7, 0).armed(at(istanbul, "2026-12-25T06:00")).day)
    }

    @Test
    fun clocksGoingForwardStillRing() {
        // Berlin, 28 March 2027: 02:00 jumps to 03:00, so 02:30 does not exist.
        val next = daily(2, 30).nextTriggerAt(at(berlin, "2027-03-28T01:00"))!!
        assertEquals(at(berlin, "2027-03-28T03:30").toInstant(), next.toInstant())
        assertEquals(at(berlin, "2027-03-29T02:30"), daily(2, 30).nextTriggerAt(next))
    }

    @Test
    fun clocksGoingBackDoNotRingTwiceOrInThePast() {
        // Berlin, 25 October 2026: 02:00–03:00 happens twice.
        val firstPass = daily(2, 30).nextTriggerAt(at(berlin, "2026-10-25T01:00"))!!
        val secondPassTenPast = at(berlin, "2026-10-25T02:10").withLaterOffsetAtOverlap()
        val next = daily(2, 30).nextTriggerAt(secondPassTenPast)!!
        assertEquals("already rang at the first 02:30", at(berlin, "2026-10-26T02:30").toInstant(), next.toInstant())
        assertEquals(at(berlin, "2026-10-26T02:30").toInstant(), daily(2, 30).nextTriggerAt(firstPass)!!.toInstant())
    }
}
