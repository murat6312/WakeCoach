package com.mehmetmetintekin.gorevlialarm.scheduling

import com.mehmetmetintekin.gorevlialarm.data.Alarm
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.ZoneId

/** Whole nights on a fake phone: the promise is "it rings, and it never lies about it". */
class AlarmEngineTest {

    // 25 December 2026 is a Friday.
    private val phone = FakePhone("2026-12-25T06:00")
    private val daily = Alarm(id = 1, hour = 7, minute = 0, repeatDays = (1..7).toSet(), snoozeEnabled = true)
    private val once = Alarm(id = 2, hour = 7, minute = 0, snoozeEnabled = true)

    private fun outcomes() = phone.engine.history.value.map { it.outcome }

    // --- The normal night -------------------------------------------------------------------

    @Test
    fun aRepeatingAlarmRingsAndIsSetForTheNextDay() {
        phone.set(daily)
        phone.passUntil("07:00")
        assertTrue(phone.isRinging)
        assertEquals("2026-12-26T07:00", phone.dayAndTime(FireKind.MAIN, 1))
        phone.pass(2)
        phone.engine.solved()
        assertEquals(listOf("07:00–07:02"), phone.sound)
        assertNull(phone.engine.session.value)
        assertEquals(setOf(FireKind.MAIN to 1), phone.registered.keys)
    }

    @Test
    fun aOneTimeAlarmTurnsOffAsSoonAsItRings() {
        phone.set(once)
        phone.passUntil("07:00")
        assertTrue(phone.isRinging)
        assertFalse(phone.alarm(2).enabled)
        assertNull(phone.at(FireKind.MAIN, 2))
    }

    @Test
    fun theSameAlarmFiringAgainDoesNotStartOver() {
        phone.set(daily)
        phone.passUntil("07:00")
        val before = phone.engine.session.value
        phone.engine.fire(FireKind.MAIN, 1)
        assertEquals(before, phone.engine.session.value)
        assertEquals(1, phone.sound.size)
    }

    @Test
    fun aDeletedAlarmNeverRings() {
        phone.set(daily)
        phone.engine.delete(1)
        assertTrue(phone.registered.isEmpty())
        phone.engine.fire(FireKind.MAIN, 1)
        assertFalse(phone.isRinging)
    }

    @Test
    fun aSecondAlarmTakesOverAndOneSolveSilencesBoth() {
        phone.set(daily)
        phone.set(once.copy(minute = 3))
        phone.passUntil("07:03")
        assertEquals(2, phone.engine.session.value?.alarmId)
        phone.engine.solved()
        assertFalse(phone.isRinging)
        phone.pass(60)
        assertEquals(1, phone.sound.size)
        assertEquals(listOf(Outcome.SOLVED, Outcome.REPLACED), outcomes())
    }

    // --- Finding 7: a snooze must survive everything ----------------------------------------

    @Test
    fun aSnoozeRingsAgainAfterFiveMinutes() {
        phone.set(daily)
        phone.passUntil("07:00")
        phone.pass(1)
        phone.engine.snooze()
        assertFalse(phone.isRinging)
        assertEquals("07:06", phone.at(FireKind.SNOOZE, 1))
        phone.pass(6)
        assertEquals(listOf("07:00–07:01", "07:06–"), phone.sound)
    }

    @Test
    fun aSnoozeSurvivesARestart() {
        phone.set(once)
        phone.passUntil("07:00")
        phone.engine.snooze()
        phone.reboot()
        assertEquals("07:05", phone.at(FireKind.SNOOZE, 2))
        phone.pass(10)
        assertEquals("07:05–", phone.sound.last())
    }

    @Test
    fun unlockingAnUpdateOrAClockSyncLeavesTheSnoozeInPlace() {
        phone.set(daily)
        phone.passUntil("07:00")
        phone.engine.snooze()
        phone.engine.restore()
        assertEquals("07:05", phone.at(FireKind.SNOOZE, 1))
        assertEquals("2026-12-26T07:00", phone.dayAndTime(FireKind.MAIN, 1))
    }

    @Test
    fun movingTheClockBackDoesNotStretchTheSnooze() {
        phone.set(daily)
        phone.passUntil("07:00")
        phone.engine.snooze()
        phone.now = phone.now.minusHours(1)
        phone.engine.restore()
        assertEquals("06:05", phone.at(FireKind.SNOOZE, 1))
    }

    @Test
    fun editingTurningOffOrDeletingAnAlarmDropsItsSnooze() {
        for (change in listOf<(AlarmEngine) -> Unit>(
            { it.save(daily.copy(hour = 9)) },
            { it.setEnabled(1, false) },
            { it.delete(1) },
        )) {
            val phone = FakePhone("2026-12-25T06:00")
            phone.set(daily)
            phone.passUntil("07:00")
            phone.engine.snooze()
            change(phone.engine)
            phone.engine.restore()
            assertNull(phone.at(FireKind.SNOOZE, 1))
        }
    }

    // --- Finding 13: alarms that could not ring ----------------------------------------------

    @Test
    fun aOneTimeAlarmMissedWhileThePhoneWasOffDoesNotSlideToTomorrow() {
        phone.set(once)
        phone.reboot(minutes = 3 * 60)
        assertFalse(phone.alarm(2).enabled)
        assertTrue(phone.registered.isEmpty())
        assertEquals(listOf("07:00 did not ring"), phone.notices)
        assertEquals(listOf(Outcome.MISSED), outcomes())
        phone.pass(24 * 60)
        assertTrue(phone.sound.isEmpty())
    }

    @Test
    fun aRepeatingAlarmMissedWhileThePhoneWasOffSaysSoOnceAndStaysSet() {
        phone.set(daily)
        phone.reboot(minutes = 3 * 60)
        phone.engine.restore()
        assertEquals(listOf("07:00 did not ring"), phone.notices)
        assertEquals("2026-12-26T07:00", phone.dayAndTime(FireKind.MAIN, 1))
    }

    @Test
    fun aPhoneThatComesBackAFewMinutesLateStillRings() {
        phone.set(once)
        phone.set(daily.copy(minute = 1))
        phone.now = phone.now.plusMinutes(59)
        phone.reboot(minutes = 4)
        phone.pass(Duration.ofSeconds(10))
        assertTrue(phone.isRinging)
        assertTrue(phone.notices.isEmpty())
        assertFalse(phone.alarm(2).enabled)
        assertEquals("2026-12-26T07:01", phone.dayAndTime(FireKind.MAIN, 1))
    }

    @Test
    fun aSnoozeMissedWhileThePhoneWasOffIsReported() {
        phone.set(once)
        phone.passUntil("07:00")
        phone.engine.snooze()
        phone.reboot(minutes = 120)
        assertEquals(listOf("07:05 did not ring"), phone.notices)
        assertTrue(phone.registered.isEmpty())
    }

    @Test
    fun landingFurtherEastTurnsAPassedOneTimeAlarmOffAndSaysSo() {
        phone.set(once)
        phone.now = phone.now.withZoneSameInstant(ZoneId.of("Asia/Tokyo"))
        phone.engine.restore()
        assertFalse(phone.alarm(2).enabled)
        assertEquals(1, phone.notices.size)
    }

    @Test
    fun aClockThatWasFarOffDoesNotCauseFalseAlarms() {
        phone.now = phone.now.withYear(1970)
        phone.set(daily)
        phone.now = phone.now.withYear(2026)
        phone.engine.restore()
        assertTrue(phone.notices.isEmpty())
        assertEquals("2026-12-25T07:00", phone.dayAndTime(FireKind.MAIN, 1))
    }

    /** A jump over the alarm makes the system fire it and report the new clock, in any order. */
    @Test
    fun aClockThatJumpsOverAnAlarmDoesNotCostTheNextDay() {
        phone.set(daily)
        phone.set(once)
        phone.now = phone.now.plusMinutes(80)
        phone.engine.restore()
        phone.engine.fire(FireKind.MAIN, 1)
        phone.engine.fire(FireKind.MAIN, 2)
        assertFalse(phone.isRinging)
        assertEquals("2026-12-26T07:00", phone.dayAndTime(FireKind.MAIN, 1))
        assertFalse(phone.alarm(2).enabled)
        assertEquals(listOf(Outcome.MISSED, Outcome.MISSED), outcomes())
    }

    @Test
    fun aSnoozeAlreadyReportedAsMissedDoesNotRing() {
        phone.set(daily)
        phone.passUntil("07:00")
        phone.engine.snooze()
        phone.now = phone.now.plusMinutes(30)
        phone.engine.restore()
        phone.engine.fire(FireKind.SNOOZE, 1)
        assertFalse(phone.isRinging)
        assertEquals("2026-12-26T07:00", phone.dayAndTime(FireKind.MAIN, 1))
    }

    @Test
    fun anAlarmFiredFarTooEarlyStillRingsAtItsTime() {
        phone.set(daily)
        phone.registered.clear()
        phone.engine.fire(FireKind.MAIN, 1)
        assertFalse(phone.isRinging)
        phone.passUntil("07:00")
        assertTrue(phone.isRinging)
        assertEquals("2026-12-26T07:00", phone.dayAndTime(FireKind.MAIN, 1))
    }

    // --- Finding 16: three rounds instead of one -----------------------------------------------

    @Test
    fun anUnsolvedAlarmRingsThreeRoundsWithBreaks() {
        phone.set(daily)
        phone.passUntil("07:00")
        phone.pass(12)
        assertFalse(phone.isRinging)
        assertEquals("07:15", phone.breakNotice)
        assertNotNull("the mission can still be solved during a break", phone.engine.session.value)
        phone.pass(120)
        assertEquals(listOf("07:00–07:10", "07:15–07:25", "07:30–07:40"), phone.sound)
        assertEquals(listOf("07:00 unsolved"), phone.notices)
        assertEquals(listOf(Outcome.TIMED_OUT), outcomes())
        assertNull(phone.breakNotice)
        assertNull(phone.engine.session.value)
    }

    @Test
    fun solvingDuringABreakEndsTheMorning() {
        phone.set(daily)
        phone.passUntil("07:12")
        phone.engine.solved()
        phone.pass(120)
        assertEquals(listOf("07:00–07:10"), phone.sound)
        assertNull(phone.breakNotice)
        assertEquals(setOf(FireKind.MAIN to 1), phone.registered.keys)
    }

    // --- Finding 18: the process dies or the phone restarts mid-ring --------------------------

    @Test
    fun ringingComesBackWithinTenSecondsOfADeadProcess() {
        phone.set(daily)
        phone.passUntil("07:02")
        phone.killProcess()
        assertFalse(phone.isRinging)
        phone.pass(Duration.ofSeconds(10))
        assertTrue(phone.isRinging)
        phone.pass(120)
        assertEquals("the round keeps its original end", "07:10", phone.sound[1].substringAfter("–"))
    }

    @Test
    fun movingTheClockBackWhileItRingsKeepsTheCheckClose() {
        phone.set(daily)
        phone.passUntil("07:00")
        phone.now = phone.now.minusMinutes(60)
        phone.engine.restore()
        phone.killProcess()
        phone.pass(Duration.ofSeconds(10))
        assertTrue(phone.isRinging)
    }

    @Test
    fun switchingThePhoneOffIsNoEscape() {
        phone.set(once)
        phone.passUntil("07:02")
        phone.reboot(minutes = 1)
        phone.pass(Duration.ofSeconds(10))
        assertTrue(phone.isRinging)
        assertEquals(2, phone.engine.session.value?.alarmId)
    }

    @Test
    fun aRestartDuringABreakKeepsTheNextRound() {
        phone.set(daily)
        phone.passUntil("07:12")
        phone.reboot(minutes = 1)
        assertEquals("07:15", phone.at(FireKind.RESUME, 1))
        phone.pass(5)
        assertTrue(phone.isRinging)
    }

    @Test
    fun aRestartLongAfterTheAlarmReportsInsteadOfRinging() {
        phone.set(daily)
        phone.passUntil("07:02")
        phone.reboot(minutes = 5 * 60)
        phone.pass(1)
        assertFalse(phone.isRinging)
        assertNull(phone.engine.session.value)
        assertEquals(listOf("07:00 unsolved"), phone.notices)
        assertEquals("2026-12-26T07:00", phone.dayAndTime(FireKind.MAIN, 1))
    }

    @Test
    fun openingTheAppWhileItRingsChangesNothing() {
        phone.set(daily)
        phone.passUntil("07:02")
        phone.engine.restore()
        phone.pass(1)
        assertEquals(listOf("07:00–"), phone.sound)
        assertEquals(1, phone.engine.session.value?.round)
    }

    // --- Finding 24: the local record -----------------------------------------------------------

    @Test
    fun historyTellsWhatHappenedNewestFirst() {
        phone.set(daily)
        phone.passUntil("07:00")
        phone.engine.snooze()
        phone.passUntil("07:06")
        phone.engine.emergencyStop()
        val (stopped, snoozed) = phone.engine.history.value
        assertEquals(Outcome.EMERGENCY_STOPPED, stopped.outcome)
        assertEquals(listOf("07:05", "07:05", "07:06"), listOf(stopped.plannedAt, stopped.rangAt!!, stopped.endedAt).map(phone::text))
        assertEquals(Outcome.SNOOZED, snoozed.outcome)
        assertTrue(stopped.onTime && snoozed.onTime)
    }

    @Test
    fun historySurvivesARestartAndKeepsThirtyRecords() {
        phone.set(daily)
        repeat(35) {
            phone.passUntil("07:00")
            phone.engine.solved()
        }
        phone.reboot()
        val history = phone.engine.history.value
        assertEquals(30, history.size)
        assertEquals("2027-01-28", java.time.Instant.ofEpochMilli(history.first().plannedAt).atZone(phone.now.zone).toLocalDate().toString())
        assertTrue(history.all { it.onTime })
    }

    @Test
    fun theTrialAlarmRingsButIsNotPartOfTheRecord() {
        phone.engine.scheduleTestAlarm()
        phone.pass(Duration.ofSeconds(15))
        assertTrue(phone.isRinging)
        phone.engine.solved()
        assertTrue(phone.engine.history.value.isEmpty())
    }
}
