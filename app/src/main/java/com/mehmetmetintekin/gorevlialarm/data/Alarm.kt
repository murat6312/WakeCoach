package com.mehmetmetintekin.gorevlialarm.data

import kotlinx.serialization.Serializable
import java.time.LocalDateTime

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
) {
    val isRepeating: Boolean get() = repeatDays.isNotEmpty()

    fun timeText(): String = "%02d:%02d".format(hour, minute)

    /** Next moment this alarm should fire, strictly after [now]. */
    fun nextTriggerAt(now: LocalDateTime = LocalDateTime.now()): LocalDateTime {
        val todayAtTime = now.toLocalDate().atTime(hour, minute)
        if (repeatDays.isEmpty()) {
            return if (todayAtTime.isAfter(now)) todayAtTime else todayAtTime.plusDays(1)
        }
        for (offset in 0..7L) {
            val candidate = todayAtTime.plusDays(offset)
            if (candidate.isAfter(now) && repeatDays.contains(candidate.dayOfWeek.value)) {
                return candidate
            }
        }
        // Unreachable: a non-empty repeatDays set always matches within 7 days.
        return todayAtTime.plusDays(7)
    }
}
