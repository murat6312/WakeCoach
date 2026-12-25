package com.mehmetmetintekin.gorevlialarm.data

import com.mehmetmetintekin.gorevlialarm.ui.timeText
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import kotlinx.serialization.Serializable

enum class MissionType { MATH, MEMORY, TYPING }

enum class Difficulty { EASY, MEDIUM, HARD }

enum class SoundPack { CLASSIC, HARDCORE, COACH }

/** [file] is a name inside the app's own sound folder, [title] what the user knows it by. */
@Serializable
data class CustomSound(val file: String, val title: String)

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
    val snoozeMinutes: Int = 5,
    /** How many snoozes one morning allows; 0 = no limit. */
    val snoozeLimit: Int = 3,
    /** Starts quietly and reaches full volume within a minute. */
    val gradual: Boolean = false,
    /** Asks "still awake?" five minutes after the mission and rings again without an answer. */
    val wakeCheck: Boolean = false,
    /** A sound of the user's own, copied into the app; [soundPack] rings if it is lost. */
    val customSound: CustomSound? = null,
    /** Made with "ring in 20 minutes"; cleared away once it has rung. */
    val quick: Boolean = false,
    /** The one day (LocalDate.toEpochDay) a repeating alarm stays silent. */
    val skipDay: Long? = null,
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
            // Two weeks: a weekly alarm that skips its day still has a next one.
            isRepeating -> (0..14L).map(today::plusDays)
                .filter { it.dayOfWeek.value in repeatDays && it.toEpochDay() != skipDay }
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
