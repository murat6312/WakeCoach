package com.mehmetmetintekin.gorevlialarm.ui.coach

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.unit.coerceAtMost
import androidx.compose.ui.util.lerp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** What the coach is up to. Every mood is a loop, so it can stay on the screen for minutes. */
enum class CoachMood { YELLING, WATCHING, ANNOYED, CHEERING, PROUD, WAVING, SLEEPING, WORRIED }

/**
 * One frame of the coach, in the units of the drawing (about 260 × 236, feet at the bottom).
 * Moods only ever change these numbers, which is why any mood can melt into any other.
 */
data class CoachPose(
    val jump: Float = 0f,
    val squash: Float = 1f,
    val headTurn: Float = 0f,
    val headDrop: Float = 0f,
    val horn: Float = 1f,
    /** How far the tongue comes up: 0 closed … 1 shouting. */
    val shout: Float = 0f,
    val leftHand: Offset = Offset(78f, 158f),
    val leftElbow: Offset = Offset(22f, 150f),
    val rightHand: Offset = Offset(138f, 160f),
    val rightElbow: Offset = Offset(192f, 156f),
    /** x is where the foot stands, y how far it is off the ground. */
    val leftFoot: Offset = Offset(84f, 0f),
    val rightFoot: Offset = Offset(128f, 0f),
    /** 1 open … 0 shut; a shut eye is a line that [smile] bends up (1) or down (-1). */
    val eyes: Float = 1f,
    val smile: Float = 0f,
    val look: Offset = Offset.Zero,
    val leftBrow: Float = 0f,
    val rightBrow: Float = 0f,
    val browDrop: Float = 0f,
    val brows: Float = 1f,
    val cheeks: Float = 0f,
    val waves: Float = 0f,
    val snore: Float = 0f,
    val nightCap: Float = 0f,
    val sweat: Float = 0f,
)

fun mix(a: CoachPose, b: CoachPose, t: Float): CoachPose = if (t >= 1f) b else CoachPose(
    jump = lerp(a.jump, b.jump, t),
    squash = lerp(a.squash, b.squash, t),
    headTurn = lerp(a.headTurn, b.headTurn, t),
    headDrop = lerp(a.headDrop, b.headDrop, t),
    horn = lerp(a.horn, b.horn, t),
    shout = lerp(a.shout, b.shout, t),
    leftHand = lerp(a.leftHand, b.leftHand, t),
    leftElbow = lerp(a.leftElbow, b.leftElbow, t),
    rightHand = lerp(a.rightHand, b.rightHand, t),
    rightElbow = lerp(a.rightElbow, b.rightElbow, t),
    leftFoot = lerp(a.leftFoot, b.leftFoot, t),
    rightFoot = lerp(a.rightFoot, b.rightFoot, t),
    eyes = lerp(a.eyes, b.eyes, t),
    smile = lerp(a.smile, b.smile, t),
    look = lerp(a.look, b.look, t),
    leftBrow = lerp(a.leftBrow, b.leftBrow, t),
    rightBrow = lerp(a.rightBrow, b.rightBrow, t),
    browDrop = lerp(a.browDrop, b.browDrop, t),
    brows = lerp(a.brows, b.brows, t),
    cheeks = lerp(a.cheeks, b.cheeks, t),
    waves = lerp(a.waves, b.waves, t),
    snore = lerp(a.snore, b.snore, t),
    nightCap = lerp(a.nightCap, b.nightCap, t),
    sweat = lerp(a.sweat, b.sweat, t),
)

/** The moment of each loop that says it best, for phones with animations turned off. */
val CoachMood.stillAt: Float
    get() = when (this) {
        CoachMood.YELLING -> 0.13f
        CoachMood.WATCHING -> 0.3f
        CoachMood.ANNOYED -> 0.09f
        CoachMood.CHEERING -> 0.24f
        CoachMood.PROUD -> 0.6f
        CoachMood.WAVING -> 0.4f
        CoachMood.SLEEPING -> 1.4f
        CoachMood.WORRIED -> 0.8f
    }

/** The pose of a mood [t] seconds into it. */
fun CoachMood.pose(t: Float): CoachPose = when (this) {
    CoachMood.YELLING -> {
        val beat = swing(t, .52f).coerceAtLeast(0f)
        CoachPose(
            squash = 1f - .03f * beat,
            headTurn = -7f - 4f * beat + 1.2f * swing(t, .13f),
            headDrop = -2f * beat,
            horn = 1f + .1f * beat,
            shout = .55f + .45f * beat,
            leftHand = Offset(12f + 3f * swing(t, .26f), 70f + 9f * swing(t, .26f)),
            leftElbow = Offset(14f, 124f),
            rightHand = Offset(168f, 168f + 3f * swing(t, .52f)),
            rightElbow = Offset(140f, 176f),
            leftFoot = Offset(78f, 0f),
            rightFoot = Offset(134f, 0f),
            look = Offset(5f, 1f),
            leftBrow = 20f,
            rightBrow = -22f,
            browDrop = 3f,
            waves = 1f,
        )
    }

    CoachMood.WATCHING -> CoachPose(
        headTurn = 3f + 2f * swing(t, 3.2f),
        squash = 1f + .01f * swing(t, 1.6f),
        rightElbow = Offset(196f, 156f),
        rightFoot = Offset(128f, swing(t, .7f).coerceAtLeast(0f) * 5f),
        eyes = .86f * blink(t, 3.7f),
        look = Offset(2f + 2f * swing(t, 5f), 7f),
        leftBrow = 6f,
        rightBrow = -12f,
        browDrop = 1f - 2f * swing(t, 4.4f).coerceAtLeast(0f),
    )

    CoachMood.ANNOYED -> CoachPose(
        headTurn = 9f * swing(t, .34f),
        headDrop = 2f,
        rightHand = Offset(172f + 9f * swing(t, .34f), 112f),
        rightElbow = Offset(176f, 160f),
        eyes = .62f,
        look = Offset(0f, 2f),
        leftBrow = 16f,
        rightBrow = -16f,
        browDrop = 6f,
    )

    CoachMood.CHEERING -> {
        val step = (t % .72f) / .72f
        val air = sin(PI.toFloat() * (step / .72f).coerceAtMost(1f))
        val landing = if (step > .72f) sin(PI.toFloat() * (step - .72f) / .28f) else 0f
        CoachPose(
            jump = -26f * air,
            squash = 1f + .05f * air - .1f * landing,
            headTurn = -6f + 3f * swing(t, .72f),
            horn = 1.03f,
            shout = .4f,
            leftHand = Offset(12f, 58f + 6f * swing(t, .36f)),
            leftElbow = Offset(12f, 116f),
            rightHand = Offset(172f, 96f - 6f * swing(t, .36f)),
            rightElbow = Offset(176f, 150f),
            leftFoot = Offset(80f - 4f * air, -7f * air),
            rightFoot = Offset(132f + 4f * air, -7f * air),
            eyes = 0f,
            smile = 1f,
            leftBrow = -8f,
            rightBrow = 8f,
            browDrop = -7f,
            cheeks = 1f,
        )
    }

    CoachMood.PROUD -> CoachPose(
        squash = 1f + .018f * swing(t, 2.4f),
        headTurn = -5f + 2f * swing(t, 2.4f),
        shout = .12f,
        leftHand = Offset(74f, 162f),
        leftElbow = Offset(20f, 146f),
        rightHand = Offset(168f, 112f + 3f * swing(t, 1.2f)),
        rightElbow = Offset(184f, 166f),
        eyes = 0f,
        smile = 1f,
        leftBrow = -6f,
        rightBrow = 6f,
        browDrop = -5f + 2f * swing(t, 2.4f),
        cheeks = 1f,
    )

    CoachMood.WAVING -> CoachPose(
        squash = 1f + .015f * swing(t, 1.8f),
        headTurn = -3f + 3f * swing(t, 1.8f),
        shout = .25f + .1f * swing(t, .9f),
        leftHand = Offset(8f + 13f * swing(t, .6f), 58f + 4f * abs(swing(t, .6f))),
        leftElbow = Offset(10f, 120f),
        rightHand = Offset(138f, 162f),
        eyes = blink(t, 3.7f),
        look = Offset(2f, 1f),
        leftBrow = -6f,
        rightBrow = 6f,
        browDrop = -5f,
        cheeks = .8f,
    )

    CoachMood.SLEEPING -> {
        val breath = swing(t, 4.2f)
        CoachPose(
            squash = 1f + .028f * breath,
            headTurn = 13f + 1.6f * breath,
            headDrop = 5f - 1.5f * breath,
            horn = 1f + .02f * breath,
            leftHand = Offset(58f, 182f + breath),
            leftElbow = Offset(42f, 158f),
            rightHand = Offset(146f, 184f + breath),
            rightElbow = Offset(158f, 160f),
            eyes = 0f,
            smile = -1f,
            brows = 0f,
            snore = 1f,
            nightCap = 1f,
        )
    }

    CoachMood.WORRIED -> CoachPose(
        headTurn = 4f + 1.5f * swing(t, .9f),
        headDrop = 1f + swing(t, .45f),
        shout = .2f,
        leftHand = Offset(30f, 96f),
        leftElbow = Offset(6f, 142f),
        rightHand = Offset(142f, 166f),
        rightElbow = Offset(182f, 156f),
        leftFoot = Offset(88f, 0f),
        rightFoot = Offset(122f, 0f),
        eyes = 1.08f * blink(t, 4.1f),
        look = Offset(3f * swing(t, 2.2f), 0f),
        leftBrow = -18f,
        rightBrow = 18f,
        browDrop = -4f,
        sweat = 1f,
    )
}

/** Goes from -1 to 1 and back once every [period] seconds. */
internal fun swing(t: Float, period: Float, shift: Float = 0f): Float =
    sin(2f * PI.toFloat() * (t / period + shift))

private fun blink(t: Float, every: Float): Float {
    val part = (t % every) / .16f
    return if (part < 1f) abs(1f - 2f * part) else 1f
}
