package com.mehmetmetintekin.gorevlialarm.data

import com.mehmetmetintekin.gorevlialarm.R

fun SoundPack.rawResId(): Int = when (this) {
    SoundPack.CLASSIC -> R.raw.classic_alarm
    SoundPack.HARDCORE -> R.raw.hardcore_alarm
    SoundPack.COACH -> R.raw.coach_alarm
}
