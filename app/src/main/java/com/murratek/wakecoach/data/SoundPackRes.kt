package com.murratek.wakecoach.data

import com.murratek.wakecoach.R

fun SoundPack.rawResId(): Int = when (this) {
    SoundPack.CLASSIC -> R.raw.classic_alarm
    SoundPack.HARDCORE -> R.raw.hardcore_alarm
    SoundPack.COACH -> R.raw.coach_alarm
}
