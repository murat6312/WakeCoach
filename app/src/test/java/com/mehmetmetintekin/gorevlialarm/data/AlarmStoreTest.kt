package com.mehmetmetintekin.gorevlialarm.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** An update or a damaged file must never empty the user's alarm list. */
class AlarmStoreTest {

    private class Memory(vararg start: Pair<String, String>) : KeyValue {
        val map = mutableMapOf(*start)
        override fun get(key: String) = map[key]
        override fun put(key: String, value: String?) {
            if (value == null) map.remove(key) else map[key] = value
        }
    }

    private fun store(main: Memory, backup: Memory = Memory()) = AlarmStore(main, backup)

    @Test
    fun savedAlarmsComeBack() {
        val main = Memory()
        val alarms = listOf(
            Alarm(id = 1, hour = 7, minute = 0, label = "İş", repeatDays = setOf(1, 5)),
            Alarm(id = 2, hour = 23, minute = 59, day = 20_812, snoozeEnabled = true, maxVolume = false),
        )
        store(main).save(alarms)
        assertEquals(alarms, store(main).alarms.value)
    }

    @Test
    fun alarmsSavedByTheFirstVersionAreRead() {
        val main = Memory("alarms" to """[{"id":3,"hour":6,"minute":30,"soundPack":"HARDCORE"}]""")
        assertEquals(
            listOf(Alarm(id = 3, hour = 6, minute = 30, soundPack = SoundPack.HARDCORE)),
            store(main).alarms.value,
        )
    }

    @Test
    fun anUnknownSoundFallsBackToTheDefaultAndKeepsTheAlarm() {
        val main = Memory("alarms" to """[{"id":3,"hour":6,"minute":30,"soundPack":"DRILL_SERGEANT","mission":"SHAKE"}]""")
        val alarm = store(main).alarms.value.single()
        assertEquals(6 to 30, alarm.hour to alarm.minute)
        assertEquals(SoundPack.COACH, alarm.soundPack)
        assertEquals(MissionType.MATH, alarm.mission)
    }

    @Test
    fun oneDamagedAlarmDoesNotTakeTheOthersWithIt() {
        val main = Memory("alarms" to """[{"id":1,"hour":"x"},{"id":2,"hour":7,"minute":0},{"id":3,"hour":99,"minute":0}]""")
        assertEquals(listOf(2), store(main).alarms.value.map { it.id })
    }

    @Test
    fun aDamagedOrMissingFileIsRestoredFromTheBackupCopy() {
        for (broken in listOf<String?>("{\"version\":2,\"alar", "", null)) {
            val main = Memory()
            val backup = Memory()
            store(main, backup).save(listOf(Alarm(id = 9, hour = 5, minute = 45)))
            main.put("alarms", broken)
            assertEquals("main file: $broken", listOf(9), store(main, backup).alarms.value.map { it.id })
        }
    }

    @Test
    fun deletingTheLastAlarmStaysDeleted() {
        val main = Memory()
        val backup = Memory()
        store(main, backup).save(listOf(Alarm(id = 9, hour = 5, minute = 45)))
        store(main, backup).save(emptyList())
        assertTrue(store(main, backup).alarms.value.isEmpty())
    }
}
