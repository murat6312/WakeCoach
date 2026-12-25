package com.mehmetmetintekin.gorevlialarm.data

import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

enum class MissionType { MATH, MEMORY, TYPING }

enum class Difficulty { EASY, MEDIUM, HARD }

enum class SoundPack { CLASSIC, HARDCORE, COACH }

@Serializable
data class Alarm(
    val id: Int,
    val hour: Int,
    val minute: Int,
    val label: String = "",
    /** java.time.DayOfWeek values: 1 = Monday .. 7 = Sunday. Empty = one-shot alarm. */
    val repeatDays: Set<Int> = emptySet(),
    val enabled: Boolean = true,
    val mission: MissionType = MissionType.MATH,
    val difficulty: Difficulty = Difficulty.MEDIUM,
    val soundPack: SoundPack = SoundPack.COACH,
    val maxVolume: Boolean = true,
    val vibrate: Boolean = true,
    val snoozeEnabled: Boolean = false,
    /** The day a one-shot alarm belongs to (LocalDate.toEpochDay); set by [armed]. */
    val day: Long? = null,
) {
    val isRepeating: Boolean get() = repeatDays.isNotEmpty()

    fun timeText(): String = "%02d:%02d".format(hour, minute)

    /** Gives a one-shot alarm its day: the next time the clock shows [hour]:[minute]. */
    fun armed(now: ZonedDateTime): Alarm {
        if (isRepeating) return copy(day = null)
        val today = now.toLocalDate()
        return copy(day = (if (on(today, now).isAfter(now)) today else today.plusDays(1)).toEpochDay())
    }

    /**
     * Next moment this alarm should fire, strictly after [now]; null for a one-shot alarm
     * whose day has gone by. Moments are compared, not wall-clock readings, so the hour that
     * repeats when clocks go back neither rings twice nor yields a time in the past.
     */
    fun nextTriggerAt(now: ZonedDateTime = ZonedDateTime.now()): ZonedDateTime? {
        val today = now.toLocalDate()
        val days = when {
            isRepeating -> (0..7L).map(today::plusDays).filter { it.dayOfWeek.value in repeatDays }
            day != null -> listOf(LocalDate.ofEpochDay(day))
            else -> listOf(today, today.plusDays(1))
        }
        return days.map { on(it, now) }.firstOrNull { it.isAfter(now) }
    }

    /** For a one-shot alarm whose moment is behind us: that moment, in epoch milliseconds. */
    fun passedAt(now: ZonedDateTime): Long? =
        if (isRepeating || day == null) null
        else on(LocalDate.ofEpochDay(day), now).takeIf { !it.isAfter(now) }?.toInstant()?.toEpochMilli()

    private fun on(date: LocalDate, now: ZonedDateTime): ZonedDateTime =
        date.atTime(LocalTime.of(hour, minute)).atZone(now.zone)
}
