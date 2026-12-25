package com.mehmetmetintekin.gorevlialarm.scheduling

import androidx.compose.runtime.remember
import androidx.compose.ui.unit.coerceAtMost
import com.mehmetmetintekin.gorevlialarm.data.Alarm
import com.mehmetmetintekin.gorevlialarm.data.AlarmStore
import com.mehmetmetintekin.gorevlialarm.data.KeyValue
import java.time.Instant
import java.time.ZonedDateTime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Why the system wakes us up. Each kind has its own registration per alarm. */
enum class FireKind {
    /** The time the user set. */
    MAIN,
    /** The end of a snooze. */
    SNOOZE,
    /** The end of a silent break between two rounds. */
    RESUME,
    /** A check, every few seconds while ringing, that the sound has not died with the process. */
    WATCH,
    /** "Still awake?" is asked, or its answer has not come. */
    CHECK,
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
    /** Snoozes used up this morning. */
    val snoozed: Int = 0,
    /** The first ring of this morning, before any snooze. */
    val since: Long = startedAt,
) {
    val roundEndsAt: Long get() = roundStartedAt + AlarmEngine.ROUND_MS
}

@Serializable
data class Snooze(val until: Long, val count: Int, val since: Long)

/** The user is up; at [askAt] the coach makes sure. */
@Serializable
data class WakeCheck(val alarmId: Int, val askAt: Long) {
    val answerBy: Long get() = askAt + AlarmEngine.ANSWER_MS
}

/** A solved mission, for the screen that says well done. [streak] is 0 after the trial alarm. */
data class WakeUp(val alarmId: Int, val rangAt: Long, val upAt: Long, val streak: Int)

/** Mornings in a row. Days without an alarm do not count against anyone. */
@Serializable
private data class Streak(val mornings: Int, val lastDay: Long)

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
    fun showSnooze(alarmId: Int, until: Long)
    fun hideSnooze(alarmId: Int)
    /** "Still awake?" It rings again unless [AlarmEngine.awake] is called before [until]. */
    fun askAwake(until: Long)
    fun hideAwake()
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
            _next.value = value.values.minOrNull()
        }

    private val _next = MutableStateFlow(planned.values.minOrNull())
    /** When the next alarm is set to ring; snoozes and checks do not count. */
    val next: StateFlow<Long?> = _next.asStateFlow()

    private val _snoozes = MutableStateFlow<Map<Int, Snooze>>(read(KEY_SNOOZES) ?: emptyMap())
    /** Alarm id → its running snooze. */
    val snoozes: StateFlow<Map<Int, Snooze>> = _snoozes.asStateFlow()

    private val _wakeCheck = MutableStateFlow<WakeCheck?>(read(KEY_WAKE_CHECK))
    val wakeCheck: StateFlow<WakeCheck?> = _wakeCheck.asStateFlow()

    private val _wakeUp = MutableStateFlow<WakeUp?>(null)
    /** Not saved: praise that arrives an hour later is no use. */
    val wakeUp: StateFlow<WakeUp?> = _wakeUp.asStateFlow()

    // --- Changes made by the user -----------------------------------------------------------

    fun save(alarm: Alarm): Alarm {
        val armed = alarm.armed(now())
        store.save(store.alarms.value.filterNot { it.id == alarm.id } + armed)
        unregister(alarm.id)
        if (armed.enabled) register(armed)
        return armed
    }

    fun setEnabled(id: Int, enabled: Boolean) {
        store.get(id)?.let { save(it.copy(enabled = enabled, skipDay = null)) }
    }

    fun delete(id: Int) {
        store.save(store.alarms.value.filterNot { it.id == id })
        unregister(id)
    }

    /** Its number may belong to a newer alarm by now. */
    fun undelete(alarm: Alarm) {
        save(if (store.get(alarm.id) == null) alarm else alarm.copy(id = store.nextId()))
    }

    /** The next ring of a repeating alarm does not happen; a running snooze still does. */
    fun skipNext(id: Int) {
        val alarm = store.get(id)?.takeIf { it.isRepeating } ?: return
        setSkipDay(alarm, alarm.nextTriggerAt(now())?.toLocalDate()?.toEpochDay())
    }

    fun unskip(id: Int) {
        store.get(id)?.let { setSkipDay(it, null) }
    }

    private fun setSkipDay(alarm: Alarm, day: Long?) {
        val changed = alarm.copy(skipDay = day)
        store.save(store.alarms.value.map { if (it.id == alarm.id) changed else it })
        if (changed.enabled) register(changed)
    }

    /** One ring, [minutes] from now, set up like [like]. Quick alarms that have rung make room. */
    fun addQuick(minutes: Int, like: Alarm): Alarm {
        store.alarms.value.filter { it.quick && !it.enabled && !isBusy(it.id) }.forEach { delete(it.id) }
        val at = now().plusMinutes(minutes.toLong()).plusSeconds(30) // to the nearest minute
        return save(
            like.copy(
                id = store.nextId(), hour = at.hour, minute = at.minute, quick = true, enabled = true,
                repeatDays = emptySet(), day = null, skipDay = null,
            )
        )
    }

    private fun isBusy(id: Int) =
        _session.value?.alarmId == id || id in _snoozes.value || _wakeCheck.value?.alarmId == id

    /** Rings once, 15 seconds from now, with default settings. Not part of the list or the record. */
    fun scheduleTestAlarm() = phone.register(FireKind.MAIN, TEST_ALARM_ID, millis() + TEST_DELAY_MS)

    // --- The system woke us up --------------------------------------------------------------

    fun fire(kind: FireKind, alarmId: Int) {
        val current = _session.value
        when (kind) {
            FireKind.WATCH, FireKind.RESUME -> if (current?.alarmId == alarmId) ring(current)
            FireKind.CHECK -> check()
            FireKind.MAIN, FireKind.SNOOZE -> {
                val alarm = store.get(alarmId)
                if (alarm == null && alarmId != TEST_ALARM_ID) return
                if (current?.alarmId == alarmId && !isStale(current)) return ring(current)
                val snooze = _snoozes.value[alarmId]?.takeIf { kind == FireKind.SNOOZE }
                val due = if (kind == FireKind.MAIN) planned[alarmId] else snooze?.until
                if (alarm != null) {
                    // When the clock jumps over an alarm, the system fires it and reports the new
                    // clock at the same time. If restore() was first, there is nothing left to do;
                    // taking it for tomorrow's alarm would cost tomorrow's.
                    if (due == null && (kind == FireKind.SNOOZE || !alarm.enabled)) return
                    if (due != null && due > millis() + SOON_MS) return phone.register(kind, alarmId, due)
                }
                planned = planned - alarmId
                // Save what follows first, whatever happens to this ring: a repeating alarm
                // is set for its next day, a one-shot alarm is off.
                if (alarm != null && kind == FireKind.MAIN && !alarm.isRepeating) turnOff(alarm)
                if (alarm != null && alarm.enabled && alarm.isRepeating) register(alarm, after = due)
                start(alarmId, plannedAt = due ?: millis(), snooze)
            }
        }
    }

    /** A new ring takes over from whatever was going on. */
    private fun start(alarmId: Int, plannedAt: Long, snooze: Snooze? = null) {
        _session.value?.let {
            finish(it, if (isStale(it)) Outcome.TIMED_OUT else Outcome.REPLACED, silence = false)
        }
        ring(
            RingSession(
                alarmId, plannedAt, startedAt = millis(),
                snoozed = snooze?.count ?: 0, since = snooze?.since ?: millis(),
            )
        )
        dropSnooze(alarmId)
        awake()
        _wakeUp.value = null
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
        for ((id, snooze) in _snoozes.value) {
            when {
                time > snooze.until + LATE_MS -> {
                    dropSnooze(id)
                    if (time - snooze.until < FORGET_MS) reportMissed(id, snooze.until)
                }
                // Never further away than a full snooze: the clock may have been moved back.
                else -> snooze(id, snooze.copy(until = snooze.until.coerceIn(time + SOON_MS, time + snoozeMs(id))))
            }
        }
        _wakeCheck.value?.let { check ->
            if (time > check.answerBy + LATE_MS) awake()
            else planCheck(check.copy(askAt = check.askAt.coerceAtMost(time + CHECK_MS)))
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

    fun solved() {
        val current = _session.value ?: return
        val trial = current.alarmId == TEST_ALARM_ID
        // Before the session ends: the ring screen closes when both are gone.
        _wakeUp.value = WakeUp(current.alarmId, current.since, millis(), if (trial) 0 else countMorning())
        end(Outcome.SOLVED)
        if (store.get(current.alarmId)?.wakeCheck == true) checkLater(true)
    }

    fun wakeUpSeen() {
        _wakeUp.value = null
    }

    fun emergencyStop() = end(Outcome.EMERGENCY_STOPPED)

    fun canSnooze(): Boolean {
        val current = _session.value ?: return false
        val alarm = store.get(current.alarmId) ?: return false
        return alarm.snoozeEnabled && (alarm.snoozeLimit == 0 || current.snoozed < alarm.snoozeLimit)
    }

    fun snooze() {
        val current = _session.value?.takeIf { canSnooze() } ?: return
        snooze(current.alarmId, Snooze(millis() + snoozeMs(current.alarmId), current.snoozed + 1, current.since))
        finish(current, Outcome.SNOOZED)
    }

    /** Up before the snooze is over: the mission comes now. A free way out would undo the alarm. */
    fun endSnooze(alarmId: Int) {
        val snooze = _snoozes.value[alarmId] ?: return
        start(alarmId, plannedAt = millis(), snooze)
    }

    // --- "Still awake?" -----------------------------------------------------------------------------

    /** For the alarm just solved: ask in five minutes, or not after all. */
    fun checkLater(on: Boolean) {
        if (!on) return awake()
        val alarmId = _wakeUp.value?.alarmId?.takeIf { store.get(it) != null } ?: return
        planCheck(WakeCheck(alarmId, askAt = millis() + CHECK_MS))
    }

    /** The answer, and the end of the check. */
    fun awake() {
        val check = _wakeCheck.value ?: return
        remember(null as WakeCheck?)
        phone.unregister(FireKind.CHECK, check.alarmId)
        phone.hideAwake()
    }

    private fun check() {
        val check = _wakeCheck.value ?: return
        when {
            millis() < check.askAt -> planCheck(check)
            millis() < check.answerBy -> {
                phone.askAwake(check.answerBy)
                phone.register(FireKind.CHECK, check.alarmId, check.answerBy)
            }
            else -> start(check.alarmId, plannedAt = check.answerBy)
        }
    }

    private fun planCheck(check: WakeCheck) {
        remember(check)
        phone.register(FireKind.CHECK, check.alarmId, check.askAt.coerceAtLeast(millis() + SOON_MS))
    }

    private fun remember(check: WakeCheck?) {
        _wakeCheck.value = check
        write(KEY_WAKE_CHECK, check)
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

    private fun countMorning(): Int {
        val today = now().toLocalDate().toEpochDay()
        val before = read<Streak>(KEY_STREAK) ?: Streak(0, lastDay = today - 1)
        val streak = if (before.lastDay == today && before.mornings > 0) before else Streak(before.mornings + 1, today)
        write(KEY_STREAK, streak)
        return streak.mornings
    }

    /** Slept through every round. Someone who was up today already may sleep through a nap alarm. */
    private fun breakStreak() {
        val today = now().toLocalDate().toEpochDay()
        if (read<Streak>(KEY_STREAK)?.lastDay != today) write(KEY_STREAK, Streak(0, today - 1))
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
        remember(null as RingSession?)
        phone.unregister(FireKind.WATCH, session.alarmId)
        phone.unregister(FireKind.RESUME, session.alarmId)
        phone.hideBreak()
        if (silence) phone.stopRinging()
        if (outcome == Outcome.TIMED_OUT && session.alarmId != TEST_ALARM_ID) breakStreak()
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
        phone.unregister(FireKind.MAIN, alarmId)
        dropSnooze(alarmId)
        if (_wakeCheck.value?.alarmId == alarmId) awake()
    }

    private fun snooze(alarmId: Int, snooze: Snooze) {
        remember(_snoozes.value + (alarmId to snooze))
        phone.register(FireKind.SNOOZE, alarmId, snooze.until)
        phone.showSnooze(alarmId, snooze.until)
    }

    private fun dropSnooze(alarmId: Int) {
        if (alarmId !in _snoozes.value) return
        remember(_snoozes.value - alarmId)
        phone.unregister(FireKind.SNOOZE, alarmId)
        phone.hideSnooze(alarmId)
    }

    private fun remember(snoozes: Map<Int, Snooze>) {
        _snoozes.value = snoozes
        write(KEY_SNOOZES, snoozes)
    }

    private fun snoozeMs(alarmId: Int): Long = (store.get(alarmId)?.snoozeMinutes ?: 5) * 60_000L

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
        const val CHECK_MINUTES = 5
        const val CHECK_MS = CHECK_MINUTES * 60_000L
        const val ANSWER_MS = 2 * 60_000L

        const val TEST_DELAY_MS = 15_000L
        /** A phone that restarts during the alarm still rings if it is back within this time. */
        private const val LATE_MS = 10 * 60_000L
        private const val FORGET_MS = 7 * 24 * 60 * 60_000L
        private const val SOON_MS = 2_000L
        private const val WATCH_MS = 8_000L

        private const val KEY_SESSION = "session"
        private const val KEY_HISTORY = "history"
        private const val KEY_PLANNED = "planned"
        private const val KEY_SNOOZES = "snoozes"
        private const val KEY_WAKE_CHECK = "wake_check"
        private const val KEY_STREAK = "streak"
    }
}
