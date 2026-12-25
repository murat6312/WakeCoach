package com.mehmetmetintekin.gorevlialarm.scheduling

import com.mehmetmetintekin.gorevlialarm.data.Alarm
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What happens around the ringing: snoozes, getting up, the check afterwards, a day off. */
class MorningTest {

    // 25 December 2026 is a Friday.
    private val phone = FakePhone("2026-12-25T06:00")
    private val daily = Alarm(id = 1, hour = 7, minute = 0, repeatDays = (1..7).toSet(), snoozeEnabled = true)
    private val engine get() = phone.engine

    private fun ringDaily(alarm: Alarm = daily) {
        phone.set(alarm)
        phone.passUntil("07:00")
        assertTrue(phone.isRinging)
    }

    // --- Snooze: how long, how often (finding 23) --------------------------------------------

    @Test
    fun aSnoozeLastsAsLongAsTheAlarmSays() {
        ringDaily(daily.copy(snoozeMinutes = 10))
        engine.snooze()
        assertEquals("07:10", phone.at(FireKind.SNOOZE, 1))
        phone.engine.restore()
        assertEquals("07:10", phone.at(FireKind.SNOOZE, 1))
        phone.pass(10)
        assertEquals("07:10–", phone.sound.last())
    }

    @Test
    fun afterTheLastAllowedSnoozeOnlyTheMissionIsLeft() {
        ringDaily(daily.copy(snoozeLimit = 2))
        repeat(2) {
            assertTrue(engine.canSnooze())
            engine.snooze()
            phone.pass(5)
        }
        assertFalse(engine.canSnooze())
        engine.snooze()
        assertTrue("the third snooze must be refused", phone.isRinging)
        engine.solved()

        phone.passUntil("07:00")
        assertTrue("tomorrow starts afresh", engine.canSnooze())
    }

    @Test
    fun withoutALimitItCanGoOn() {
        ringDaily(daily.copy(snoozeLimit = 0))
        repeat(12) {
            assertTrue(engine.canSnooze())
            engine.snooze()
            phone.pass(5)
            assertTrue(phone.isRinging)
        }
    }

    @Test
    fun anAlarmWithoutSnoozeCannotBeSnoozed() {
        ringDaily(daily.copy(snoozeEnabled = false))
        assertFalse(engine.canSnooze())
        engine.snooze()
        assertTrue(phone.isRinging)
    }

    @Test
    fun aSnoozeIsAnnouncedUntilItRings() {
        ringDaily()
        engine.snooze()
        assertEquals(mapOf(1 to "07:05"), phone.snoozeNotices)
        phone.reboot()
        assertEquals(mapOf(1 to "07:05"), phone.snoozeNotices)
        phone.pass(5)
        assertTrue(phone.snoozeNotices.isEmpty())
    }

    @Test
    fun gettingUpDuringASnoozeStillTakesTheMission() {
        ringDaily()
        engine.snooze()
        phone.pass(2)
        engine.endSnooze(1)
        assertTrue(phone.isRinging)
        assertNull(phone.at(FireKind.SNOOZE, 1))
        assertTrue(phone.snoozeNotices.isEmpty())
        engine.solved()
        phone.pass(30)
        assertEquals(listOf("07:00–07:00", "07:02–07:02"), phone.sound)
    }

    // --- The moment of getting up (finding 29) -------------------------------------------------

    @Test
    fun gettingUpCountsFromTheFirstRing() {
        ringDaily()
        phone.pass(1)
        engine.snooze()
        phone.pass(5)
        phone.pass(2)
        engine.solved()
        val up = engine.wakeUp.value
        assertNotNull(up)
        assertEquals("07:00", phone.text(up!!.rangAt))
        assertEquals("07:08", phone.text(up.upAt))
        engine.wakeUpSeen()
        assertNull(engine.wakeUp.value)
    }

    @Test
    fun morningsInARowAreCountedOnceADay() {
        phone.set(daily)
        phone.set(daily.copy(id = 2, hour = 8))
        for (expected in 1..3) {
            phone.passUntil("07:00")
            engine.solved()
            assertEquals(expected, engine.wakeUp.value?.streak)
            phone.passUntil("08:00")
            engine.solved()
            assertEquals(expected, engine.wakeUp.value?.streak)
        }
    }

    @Test
    fun daysWithoutAnAlarmDoNotBreakTheRow() {
        phone.set(daily.copy(repeatDays = (1..5).toSet()))
        phone.passUntil("07:00") // Friday
        engine.solved()
        phone.pass(3 * 24 * 60L) // Monday
        engine.solved()
        assertEquals(2, engine.wakeUp.value?.streak)
    }

    @Test
    fun sleepingThroughItBreaksTheRow() {
        ringDaily()
        engine.solved()
        phone.pass(2 * 24 * 60L - 60) // all of Saturday's rounds go by
        phone.passUntil("07:00")
        engine.solved()
        assertEquals(1, engine.wakeUp.value?.streak)
    }

    @Test
    fun anEmergencyStopNeitherCountsNorBreaks() {
        ringDaily()
        engine.solved()
        phone.passUntil("07:00")
        engine.wakeUpSeen()
        engine.emergencyStop()
        assertNull("no praise for an emergency", engine.wakeUp.value)
        phone.passUntil("07:00")
        engine.solved()
        assertEquals(2, engine.wakeUp.value?.streak)
    }

    @Test
    fun theTrialAlarmIsNotAMorning() {
        engine.scheduleTestAlarm()
        phone.pass(1)
        engine.solved()
        assertEquals(0, engine.wakeUp.value?.streak)
        ringDaily()
        engine.solved()
        assertEquals(1, engine.wakeUp.value?.streak)
    }

    // --- "Still awake?" -------------------------------------------------------------------------

    private val checked = daily.copy(wakeCheck = true)

    @Test
    fun nobodyAnsweringTheCheckBringsTheAlarmBack() {
        ringDaily(checked)
        engine.solved()
        phone.pass(4)
        assertNull(phone.awakeNotice)
        phone.pass(1)
        assertEquals("07:07", phone.awakeNotice)
        assertFalse(phone.isRinging)
        phone.pass(2)
        assertTrue(phone.isRinging)
        assertNull(phone.awakeNotice)
        assertEquals("07:07–", phone.sound.last())
    }

    @Test
    fun answeringTheCheckIsTheEndOfIt() {
        ringDaily(checked)
        engine.solved()
        phone.pass(5)
        engine.awake()
        assertNull(phone.awakeNotice)
        phone.pass(60)
        assertEquals(1, phone.sound.size)
    }

    @Test
    fun theCheckCanBeAskedForAndCalledOffAfterGettingUp() {
        ringDaily()
        engine.solved()
        assertNull(engine.wakeCheck.value)
        engine.checkLater(true)
        assertNotNull(engine.wakeCheck.value)
        engine.checkLater(false)
        phone.pass(60)
        assertEquals(1, phone.sound.size)
        assertEquals(setOf(FireKind.MAIN to 1), phone.registered.keys)
    }

    @Test
    fun theCheckSurvivesARestart() {
        ringDaily(checked)
        engine.solved()
        phone.reboot(minutes = 2)
        phone.pass(3)
        assertEquals("07:07", phone.awakeNotice)
        phone.reboot(minutes = 1)
        phone.pass(2)
        assertTrue(phone.isRinging)
    }

    @Test
    fun aCheckLongPastIsForgotten() {
        ringDaily(checked)
        engine.solved()
        phone.reboot(minutes = 120)
        phone.pass(10)
        assertFalse(phone.isRinging)
        assertNull(engine.wakeCheck.value)
    }

    @Test
    fun movingTheClockBackDoesNotPostponeTheCheck() {
        ringDaily(checked)
        engine.solved()
        phone.now = phone.now.minusHours(1)
        engine.restore()
        phone.pass(5)
        assertNotNull(phone.awakeNotice)
    }

    @Test
    fun onlyASolvedMissionIsChecked() {
        ringDaily(checked)
        engine.emergencyStop()
        assertNull(engine.wakeCheck.value)
        phone.passUntil("07:00")
        engine.snooze()
        assertNull(engine.wakeCheck.value)
    }

    @Test
    fun anotherAlarmOrDeletingThisOneEndsTheCheck() {
        ringDaily(checked)
        phone.set(daily.copy(id = 2, minute = 3))
        engine.solved()
        phone.pass(3)
        assertNull(engine.wakeCheck.value)
        engine.solved()
        phone.pass(10)
        assertFalse(phone.isRinging)

        phone.passUntil("07:00")
        engine.solved()
        engine.delete(1)
        assertNull(engine.wakeCheck.value)
    }

    // --- A day off (finding 38) -------------------------------------------------------------------

    @Test
    fun skippingTheNextOneSkipsOnlyThatOne() {
        phone.set(daily)
        engine.skipNext(1)
        assertEquals("2026-12-26T07:00", phone.dayAndTime(FireKind.MAIN, 1))
        phone.engine.restore()
        assertEquals("2026-12-26T07:00", phone.dayAndTime(FireKind.MAIN, 1))
        phone.passUntil("07:00")
        assertFalse("today was skipped", phone.isRinging)
        phone.passUntil("07:00")
        assertTrue(phone.isRinging)
        assertEquals("2026-12-27T07:00", phone.dayAndTime(FireKind.MAIN, 1))
    }

    @Test
    fun aSkippedDayCanBeTakenBack() {
        phone.set(daily)
        engine.skipNext(1)
        engine.unskip(1)
        assertEquals("2026-12-25T07:00", phone.dayAndTime(FireKind.MAIN, 1))
    }

    @Test
    fun aWeeklyAlarmSkipsAWholeWeek() {
        phone.set(daily.copy(repeatDays = setOf(5)))
        engine.skipNext(1)
        assertEquals("2027-01-01T07:00", phone.dayAndTime(FireKind.MAIN, 1))
    }

    @Test
    fun turningAnAlarmOffAndOnForgetsTheDayOff() {
        phone.set(daily)
        engine.skipNext(1)
        engine.setEnabled(1, false)
        engine.setEnabled(1, true)
        assertEquals("2026-12-25T07:00", phone.dayAndTime(FireKind.MAIN, 1))
    }

    @Test
    fun aDayOffIsNoWayOutOfASnooze() {
        ringDaily()
        engine.snooze()
        engine.skipNext(1)
        phone.pass(5)
        assertTrue(phone.isRinging)
    }

    // --- Quick alarm and undo ------------------------------------------------------------------------

    @Test
    fun aQuickAlarmRingsAfterThatManyMinutes() {
        phone.now = phone.now.plusSeconds(20)
        val quick = engine.addQuick(20, Alarm(id = 0, hour = 0, minute = 0, label = "nap"))
        assertEquals("06:20", phone.at(FireKind.MAIN, quick.id))
        phone.passUntil("06:20")
        assertTrue(phone.isRinging)
    }

    @Test
    fun aUsedQuickAlarmMakesRoomForTheNext() {
        phone.set(daily)
        engine.addQuick(20, Alarm(id = 0, hour = 0, minute = 0))
        engine.addQuick(30, Alarm(id = 0, hour = 0, minute = 0))
        assertEquals("both still have to ring", 3, phone.store.alarms.value.size)
        phone.passUntil("06:30")
        engine.solved()
        engine.addQuick(10, Alarm(id = 0, hour = 0, minute = 0))
        assertEquals(2, phone.store.alarms.value.size)
    }

    @Test
    fun aDeletedAlarmComesBackAsItWas() {
        phone.set(daily)
        val gone = phone.alarm(1)
        engine.delete(1)
        assertNull(phone.at(FireKind.MAIN, 1))
        val other = phone.set(daily.copy(id = phone.store.nextId(), hour = 9))
        engine.undelete(gone)
        assertEquals(2, phone.store.alarms.value.size)
        assertEquals(9, phone.alarm(other.id).hour)
        val back = phone.store.alarms.value.first { it.hour == 7 }
        assertEquals("07:00", phone.at(FireKind.MAIN, back.id))
    }
}
