package com.mehmetmetintekin.gorevlialarm.ui

import androidx.annotation.StringRes
import com.mehmetmetintekin.gorevlialarm.R
import com.mehmetmetintekin.gorevlialarm.data.Difficulty
import com.mehmetmetintekin.gorevlialarm.data.MissionType
import com.mehmetmetintekin.gorevlialarm.data.SoundPack

@StringRes
fun missionName(mission: MissionType): Int = when (mission) {
    MissionType.MATH -> R.string.mission_math
    MissionType.MEMORY -> R.string.mission_memory
    MissionType.TYPING -> R.string.mission_typing
}

@StringRes
fun difficultyName(difficulty: Difficulty): Int = when (difficulty) {
    Difficulty.EASY -> R.string.difficulty_easy
    Difficulty.MEDIUM -> R.string.difficulty_medium
    Difficulty.HARD -> R.string.difficulty_hard
}

@StringRes
fun soundName(pack: SoundPack): Int = when (pack) {
    SoundPack.CLASSIC -> R.string.sound_classic
    SoundPack.HARDCORE -> R.string.sound_hardcore
    SoundPack.COACH -> R.string.sound_coach
}
