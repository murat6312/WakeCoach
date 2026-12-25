package com.mehmetmetintekin.gorevlialarm.reliability

import androidx.annotation.ArrayRes
import com.mehmetmetintekin.gorevlialarm.R
import com.mehmetmetintekin.gorevlialarm.reliability.GuideStep.CHOOSE
import com.mehmetmetintekin.gorevlialarm.reliability.GuideStep.LOCK
import com.mehmetmetintekin.gorevlialarm.reliability.GuideStep.MENU
import com.mehmetmetintekin.gorevlialarm.reliability.GuideStep.PUT_IN
import com.mehmetmetintekin.gorevlialarm.reliability.GuideStep.TAKE_OUT
import com.mehmetmetintekin.gorevlialarm.reliability.GuideStep.TURN_OFF
import com.mehmetmetintekin.gorevlialarm.reliability.GuideStep.TURN_ON

/**
 * Brands that stop background apps in their own way, with their own menus. The system has no
 * way to ask whether these are set, so the user gets the steps and never a green tick.
 */
enum class PhoneBrand(
    val title: String,
    @ArrayRes val steps: Int,
    /** One picture for each step. */
    val pictures: List<GuideStep>,
    private vararg val names: String,
) {
    SAMSUNG("Samsung", R.array.steps_samsung, listOf(MENU, TAKE_OUT, PUT_IN, CHOOSE), "samsung"),
    XIAOMI("Xiaomi, Redmi, POCO", R.array.steps_xiaomi, listOf(TURN_ON, CHOOSE, TURN_ON, TURN_ON), "xiaomi", "redmi", "poco"),
    OPPO("Oppo, Realme, OnePlus", R.array.steps_oppo, listOf(MENU, TURN_ON, TURN_ON, LOCK), "oppo", "realme", "oneplus"),
    VIVO("vivo, iQOO", R.array.steps_vivo, listOf(TURN_ON, MENU, TURN_ON), "vivo", "iqoo"),
    HUAWEI("Huawei, Honor", R.array.steps_huawei, listOf(MENU, TURN_OFF, TURN_ON), "huawei", "honor"),
    TECNO("Tecno, Infinix", R.array.steps_tecno, listOf(MENU, TURN_ON, TURN_OFF), "tecno", "infinix", "itel");

    /** Some phones say "TECNO MOBILE LIMITED", so only the beginning counts. */
    fun matches(name: String): Boolean = names.any { name.startsWith(it, ignoreCase = true) }
}

fun phoneBrandOf(manufacturer: String, brand: String): PhoneBrand? =
    PhoneBrand.entries.firstOrNull { it.matches(manufacturer) || it.matches(brand) }

/** What the hand does in a step of the guide. */
enum class GuideStep { MENU, TURN_ON, TURN_OFF, CHOOSE, TAKE_OUT, PUT_IN, LOCK }
