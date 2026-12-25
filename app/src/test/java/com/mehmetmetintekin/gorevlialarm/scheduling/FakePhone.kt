package com.mehmetmetintekin.gorevlialarm.scheduling

import com.mehmetmetintekin.gorevlialarm.data.Alarm
import com.mehmetmetintekin.gorevlialarm.data.AlarmStore
import com.mehmetmetintekin.gorevlialarm.data.KeyValue
import java.time.Duration
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * A phone in memory: a clock, a disk, the system's alarm registrations and a loudspeaker.
 * Restarting it or killing the app loses exactly what a real phone loses, so whole nights
 * can be played through in a unit test.
 */
class FakePhone(start: String, zone: String = "Europe/Istanbul") : Phone {

    private class Disk : KeyValue {
        val map = mutableMapOf<String, String>()
        override fun get(key: String) = map[key]
        override fun put(key: String, value: String?) {
            if (value == null) map.remove(key) else map[key] = value
        }
    }

    private val alarmFile = Disk()
    private val backupFile = Disk()
    private val stateFile = Disk()

    var now: ZonedDateTime = LocalDateTime.parse(start).atZone(ZoneId.of(zone))
    val registered = mutableMapOf<Pair<FireKind, Int>, Long>()

    /** Start and end of every stretch of sound, as "HH:mm" or "HH:mm:ss". */
    val sound = mutableListOf<String>()
    val notices = mutableListOf<String>()
    var breakNotice: String? = null
    var awakeNotice: String? = null
    val snoozeNotices = mutableMapOf<Int, String>()

    override var isRinging = false
        private set

    lateinit var store: AlarmStore
        private set
    lateinit var engine: AlarmEngine
        private set

    init {
        startProcess()
    }

    private fun startProcess() {
        store = AlarmStore(alarmFile, backupFile)
        engine = AlarmEngine(store, stateFile, this) { now }
    }

    override fun register(kind: FireKind, alarmId: Int, at: Long) {
        registered[kind to alarmId] = at
    }

    override fun unregister(kind: FireKind, alarmId: Int) {
        registered.remove(kind to alarmId)
    }

    override fun startRinging(alarmId: Int) {
        if (!isRinging) sound += clock() + "–"
        isRinging = true
    }

    override fun stopRinging() {
        if (isRinging) sound[sound.lastIndex] += clock()
        isRinging = false
    }

    override fun showMissed(plannedAt: Long, rang: Boolean) {
        notices += "${text(plannedAt)} ${if (rang) "unsolved" else "did not ring"}"
    }

    override fun showBreak(resumeAt: Long) {
        breakNotice = text(resumeAt)
    }

    override fun hideBreak() {
        breakNotice = null
    }

    override fun showSnooze(alarmId: Int, until: Long) {
        snoozeNotices[alarmId] = text(until)
    }

    override fun hideSnooze(alarmId: Int) {
        snoozeNotices.remove(alarmId)
    }

    override fun askAwake(until: Long) {
        awakeNotice = text(until)
    }

    override fun hideAwake() {
        awakeNotice = null
    }

    fun clock(): String = text(now.toInstant().toEpochMilli())

    fun text(at: Long): String = java.time.Instant.ofEpochMilli(at).atZone(now.zone).toLocalTime().toString()

    fun at(kind: FireKind, alarmId: Int): String? = registered[kind to alarmId]?.let(::text)

    /** What the system says will ring next, with the day: "2026-12-26T07:00". */
    fun dayAndTime(kind: FireKind, alarmId: Int): String? = registered[kind to alarmId]
        ?.let { java.time.Instant.ofEpochMilli(it).atZone(now.zone).toLocalDateTime().toString() }

    /** Lets time pass; the system fires what is due and the ringing service counts its rounds. */
    fun pass(duration: Duration) {
        val until = now.plus(duration)
        while (true) {
            val due = registered.entries.minByOrNull { it.value }
            val roundEnd = engine.session.value?.roundEndsAt?.takeIf { isRinging }
            val next = listOfNotNull(due?.value, roundEnd).minOrNull() ?: break
            if (next > until.toInstant().toEpochMilli()) break
            now = maxOf(now, java.time.Instant.ofEpochMilli(next).atZone(now.zone))
            if (next == roundEnd) {
                engine.roundOver()
            } else {
                registered.remove(due!!.key)
                engine.fire(due.key.first, due.key.second)
            }
        }
        now = until
    }

    fun pass(minutes: Long) = pass(Duration.ofMinutes(minutes))

    fun passUntil(time: String) {
        var target = now.toLocalDate().atTime(java.time.LocalTime.parse(time)).atZone(now.zone)
        if (!target.isAfter(now)) target = target.plusDays(1)
        pass(Duration.between(now, target))
    }

    /** The system kills the process: sound and timers die, disk and registrations survive. */
    fun killProcess() {
        if (isRinging) sound[sound.lastIndex] += clock()
        isRinging = false
        startProcess()
    }

    /** Battery out for [minutes]; registrations are gone, then the boot broadcast arrives. */
    fun reboot(minutes: Long = 1) {
        if (isRinging) sound[sound.lastIndex] += clock()
        isRinging = false
        registered.clear()
        breakNotice = null
        awakeNotice = null
        snoozeNotices.clear()
        now = now.plusMinutes(minutes)
        startProcess()
        engine.restore()
    }

    fun set(alarm: Alarm) = engine.save(alarm)

    fun alarm(id: Int): Alarm = store.alarms.value.first { it.id == id }
}
