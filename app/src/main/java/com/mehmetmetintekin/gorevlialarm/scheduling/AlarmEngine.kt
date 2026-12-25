package com.mehmetmetintekin.gorevlialarm.scheduling

import com.mehmetmetintekin.gorevlialarm.data.Alarm
import com.mehmetmetintekin.gorevlialarm.data.AlarmStore
import com.mehmetmetintekin.gorevlialarm.data.KeyValue
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.ZonedDateTime

/** Why the system wakes us up. Each kind has its own registration per alarm. */
enum class FireKind {
    /** The time the user set. */
    MAIN,
    /** Five minutes after a snooze. */
    SNOOZE,
    /** The end of a silent break between two rounds. */
    RESUME,
    /** A check, every few seconds while ringing, that the sound has not died with the process. */
    WATCH,
}

/**
 * The alarm that is ringing, or resting between two rounds. Saved to disk, so a killed
 * process or a restart of the phone does not silence it; it ends only when the user ends it
 * or the last round is over.
 */
@Serializable
data class RingSession(
    val alarmId: Int,
    val plannedAt: Long,
    val startedAt: Long,
    val round: Int = 1,
    val roundStartedAt: Long = startedAt,
    /** Set during the break: when the next round starts. */
    val resumeAt: Long? = null,
) {
    val roundEndsAt: Long get() = roundStartedAt + AlarmEngine.ROUND_MS
}

enum class Outcome { SOLVED, SNOOZED, EMERGENCY_STOPPED, TIMED_OUT, MISSED, REPLACED }

/** One line of the local record that answers "did it really ring?". Never leaves the phone. */
@Serializable
data class RingRecord(
    val alarmId: Int,
    val plannedAt: Long,
    /** Null when it did not ring at all. */
    val rangAt: Long?,
    val endedAt: Long,
    val outcome: Outcome,
) {
    val onTime: Boolean get() = rangAt != null && rangAt - plannedAt <= 60_000L
}

/** What the engine asks of the phone; replaced by a fake phone in unit tests. */
interface Phone {
    fun register(kind: FireKind, alarmId: Int, at: Long)
    fun unregister(kind: FireKind, alarmId: Int)

    /** True while the ringing service is alive in this process. */
    val isRinging: Boolean
    fun startRinging(alarmId: Int)
    fun stopRinging()

    fun showMissed(plannedAt: Long, rang: Boolean)
    fun showBreak(resumeAt: Long)
    fun hideBreak()
}

/**
 * Everything that decides when an alarm rings, and what is remembered about it. All state is
 * on disk before a method returns, so the process may die at any point. Main thread only.
 */
class AlarmEngine(
    private val store: AlarmStore,
    private val state: KeyValue,
    private val phone: Phone,
    private val now: () -> ZonedDateTime = ZonedDateTime::now,
) {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

    private val _session = MutableStateFlow<RingSession?>(read(KEY_SESSION))
    val session: StateFlow<RingSession?> = _session.asStateFlow()

    private val _history = MutableStateFlow<List<RingRecord>>(read(KEY_HISTORY) ?: emptyList())
    /** The last [HISTORY_SIZE] alarms, newest first. */
    val history: StateFlow<List<RingRecord>> = _history.asStateFlow()

    /** Alarm id → when it should ring. An entry still here after its time did not ring. */
    private var planned: Map<Int, Long> = read(KEY_PLANNED) ?: emptyMap()
        set(value) {
            field = value
            write(KEY_PLANNED, value)
        }

    /** Alarm id → when the snooze ends. */
    private var snoozes: Map<Int, Long> = read(KEY_SNOOZES) ?: emptyMap()
        set(value) {
            field = value
            write(KEY_SNOOZES, value)
        }

    // --- Changes made by the user -----------------------------------------------------------

    fun save(alarm: Alarm): Alarm {
        val armed = alarm.armed(now())
        store.save(store.alarms.value.filterNot { it.id == alarm.id } + armed)
        unregister(alarm.id)
        if (armed.enabled) register(armed)
        return armed
    }

    fun setEnabled(id: Int, enabled: Boolean) {
        store.get(id)?.let { save(it.copy(enabled = enabled)) }
    }

    fun delete(id: Int) {
        store.save(store.alarms.value.filterNot { it.id == id })
        unregister(id)
    }

    /** Rings once, 15 seconds from now, with default settings. Not part of the list or the record. */
    fun scheduleTestAlarm() = phone.register(FireKind.MAIN, TEST_ALARM_ID, millis() + TEST_DELAY_MS)

    // --- The system woke us up --------------------------------------------------------------

    fun fire(kind: FireKind, alarmId: Int) {
        val current = _session.value
        when (kind) {
            FireKind.WATCH, FireKind.RESUME -> if (current?.alarmId == alarmId) ring(current)
            FireKind.MAIN, FireKind.SNOOZE -> {
                val alarm = store.get(alarmId)
                if (alarm == null && alarmId != TEST_ALARM_ID) return
                if (current?.alarmId == alarmId && !isStale(current)) return ring(current)
                val due = if (kind == FireKind.MAIN) planned[alarmId] else snoozes[alarmId]
                if (alarm != null) {
                    // When the clock jumps over an alarm, the system fires it and reports the new
                    // clock at the same time. If restore() was first, there is nothing left to do;
                    // taking it for tomorrow's alarm would cost tomorrow's.
                    if (due == null && (kind == FireKind.SNOOZE || !alarm.enabled)) return
                    if (due != null && due > millis() + SOON_MS) return phone.register(kind, alarmId, due)
                }
                if (current != null) {
                    finish(current, if (isStale(current)) Outcome.TIMED_OUT else Outcome.REPLACED, silence = false)
                }

                snoozes = snoozes - alarmId
                planned = planned - alarmId
                // Save what follows first, whatever happens to this ring: a repeating alarm
                // is set for its next day, a one-shot alarm is off.
                if (alarm != null && kind == FireKind.MAIN && !alarm.isRepeating) turnOff(alarm)
                if (alarm != null && alarm.enabled && alarm.isRepeating) register(alarm, after = due)
                ring(RingSession(alarmId, plannedAt = due ?: millis(), startedAt = millis()))
            }
        }
    }

    /**
     * Puts every registration back: after a restart (also before the first unlock), an app
     * update, a clock or time-zone change, and each time the app is opened. Safe to call at
     * any time. Alarms whose time passed meanwhile ring now if they are only a little late;
     * otherwise the user is told instead of finding out alone.
     */
    fun restore() {
        restoreSession()
        val time = millis()
        for (alarm in store.alarms.value.filter { it.enabled }) {
            // Passed without ringing? For a one-shot alarm the clock or the time zone may also
            // have jumped over its hour, so its own day counts as well.
            val due = planned[alarm.id]?.takeIf { it <= time } ?: alarm.passedAt(now())
            when {
                due == null -> register(alarm)
                time <= due + LATE_MS -> {
                    planned = planned + (alarm.id to due)
                    phone.register(FireKind.MAIN, alarm.id, time + SOON_MS)
                }
                else -> {
                    planned = planned - alarm.id
                    // A gap this long is a clock that was wrong, not a phone that was off.
                    if (time - due < FORGET_MS) reportMissed(alarm.id, due)
                    if (alarm.isRepeating) register(alarm) else turnOff(alarm)
                }
            }
        }
        for ((id, until) in snoozes) {
            when {
                time > until + LATE_MS -> {
                    snoozes = snoozes - id
                    if (time - until < FORGET_MS) reportMissed(id, until)
                }
                // Never further away than a full snooze: the clock may have been moved back.
                else -> snooze(id, until.coerceIn(time + SOON_MS, time + SNOOZE_MS))
            }
        }
    }

    private fun restoreSession() {
        val current = _session.value ?: return
        // Set anew: after the clock was moved back, the next check would be hours away.
        if (phone.isRinging) return phone.register(FireKind.WATCH, current.alarmId, millis() + WATCH_MS)
        when {
            isStale(current) -> {
                finish(current, Outcome.TIMED_OUT)
                phone.showMissed(current.plannedAt, rang = true)
            }
            current.resumeAt != null -> phone.register(FireKind.RESUME, current.alarmId, current.resumeAt.coerceIn(millis() + SOON_MS, millis() + BREAK_MS))
            else -> phone.register(FireKind.WATCH, current.alarmId, millis() + SOON_MS)
        }
    }

    /** The phone was off, or the app was stopped, for the rest of this alarm's rounds. */
    private fun isStale(session: RingSession): Boolean =
        millis() > (session.resumeAt ?: session.roundEndsAt) + LATE_MS

    // --- How a ringing alarm ends -------------------------------------------------------------

    fun solved() = end(Outcome.SOLVED)

    fun emergencyStop() = end(Outcome.EMERGENCY_STOPPED)

    fun snooze() {
        val current = _session.value ?: return
        snooze(current.alarmId, millis() + SNOOZE_MS)
        finish(current, Outcome.SNOOZED)
    }

    /** For the ring screen, once it is in front: starts the sound if the system had refused to. */
    fun ensureRinging() {
        _session.value?.takeIf { it.resumeAt == null }?.let(::ring)
    }

    /** The ringing service calls this when a round has lasted [ROUND_MS]. */
    fun roundOver() {
        val current = _session.value ?: return
        if (current.round >= ROUNDS) {
            finish(current, Outcome.TIMED_OUT)
            phone.showMissed(current.plannedAt, rang = true)
            return
        }
        val resumeAt = millis() + BREAK_MS
        remember(current.copy(resumeAt = resumeAt))
        phone.unregister(FireKind.WATCH, current.alarmId)
        phone.register(FireKind.RESUME, current.alarmId, resumeAt)
        phone.stopRinging()
        phone.showBreak(resumeAt)
    }

    private fun end(outcome: Outcome) {
        _session.value?.let { finish(it, outcome) }
    }

    /** Starts the sound for [session], or makes sure it is still there. */
    private fun ring(session: RingSession) {
        val ringing = if (session.resumeAt == null) session else session.copy(
            round = session.round + 1, roundStartedAt = millis(), resumeAt = null,
        )
        if (ringing != _session.value) remember(ringing)
        phone.hideBreak()
        // If the process dies, this brings a new one up. Each check sets the next.
        phone.register(FireKind.WATCH, session.alarmId, millis() + WATCH_MS)
        phone.startRinging(session.alarmId)
    }

    private fun finish(session: RingSession, outcome: Outcome, silence: Boolean = true) {
        remember(null)
        phone.unregister(FireKind.WATCH, session.alarmId)
        phone.unregister(FireKind.RESUME, session.alarmId)
        phone.hideBreak()
        if (silence) phone.stopRinging()
        record(RingRecord(session.alarmId, session.plannedAt, session.startedAt, millis(), outcome))
    }

    // --- Bookkeeping ----------------------------------------------------------------------------

    /** [after] keeps an alarm that fired a moment early from being set for the same minute again. */
    private fun register(alarm: Alarm, after: Long? = null) {
        val from = maxOf(now(), Instant.ofEpochMilli(after ?: 0).atZone(now().zone))
        val at = alarm.nextTriggerAt(from)?.toInstant()?.toEpochMilli() ?: return
        planned = planned + (alarm.id to at)
        phone.register(FireKind.MAIN, alarm.id, at)
    }

    private fun unregister(alarmId: Int) {
        planned = planned - alarmId
        snoozes = snoozes - alarmId
        phone.unregister(FireKind.MAIN, alarmId)
        phone.unregister(FireKind.SNOOZE, alarmId)
    }

    private fun snooze(alarmId: Int, until: Long) {
        snoozes = snoozes + (alarmId to until)
        phone.register(FireKind.SNOOZE, alarmId, until)
    }

    private fun turnOff(alarm: Alarm) =
        store.save(store.alarms.value.map { if (it.id == alarm.id) it.copy(enabled = false) else it })

    private fun reportMissed(alarmId: Int, due: Long) {
        record(RingRecord(alarmId, due, rangAt = null, endedAt = millis(), Outcome.MISSED))
        phone.showMissed(due, rang = false)
    }

    private fun record(record: RingRecord) {
        if (record.alarmId == TEST_ALARM_ID) return
        _history.value = (listOf(record) + _history.value).take(HISTORY_SIZE)
        write(KEY_HISTORY, _history.value)
    }

    private fun remember(session: RingSession?) {
        _session.value = session
        write(KEY_SESSION, session)
    }

    private fun millis(): Long = now().toInstant().toEpochMilli()

    private inline fun <reified T> read(key: String): T? =
        state.get(key)?.let { runCatching { json.decodeFromString<T>(it) }.getOrNull() }

    private inline fun <reified T> write(key: String, value: T?) =
        state.put(key, value?.let { json.encodeToString(it) })

    companion object {
        const val TEST_ALARM_ID = -1000
        const val HISTORY_SIZE = 30

        const val ROUNDS = 3
        const val ROUND_MS = 10 * 60_000L
        const val BREAK_MS = 5 * 60_000L
        const val SNOOZE_MINUTES = 5
        const val SNOOZE_MS = SNOOZE_MINUTES * 60_000L

        private const val TEST_DELAY_MS = 15_000L
        /** A phone that restarts during the alarm still rings if it is back within this time. */
        private const val LATE_MS = 10 * 60_000L
        private const val FORGET_MS = 7 * 24 * 60 * 60_000L
        private const val SOON_MS = 2_000L
        private const val WATCH_MS = 8_000L

        private const val KEY_SESSION = "session"
        private const val KEY_HISTORY = "history"
        private const val KEY_PLANNED = "planned"
        private const val KEY_SNOOZES = "snoozes"
    }
}
