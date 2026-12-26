package com.mehmetmetintekin.gorevlialarm.ui.coach

import android.animation.ValueAnimator
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.coerceAtMost
import kotlin.math.PI
import kotlin.math.sin

/** Colours that depend on what the coach stands on; the rest of him is always the same. */
enum class CoachLook(val limbs: Color, val horn: Color, val hornShade: Color, val hornRim: Color) {
    ON_NIGHT(Color(0xFFFFF1DE), Color(0xFFFFC94A), Color(0xFFF0AE2B), Color(0xFFFFDF8C)),
    ON_CREAM(Color(0xFF2A1E3F), Color(0xFFFFC94A), Color(0xFFF0AE2B), Color(0xFFFFDF8C)),
    ON_SUN(Color(0xFF2A1E3F), Color(0xFFFFF1DE), Color(0xFFEBCFA2), Color(0xFFFFFFFF)),
}

private const val WIDTH = 268f
private const val HEIGHT = 262f
private const val LEFT = 6f
private const val TOP = 24f
private const val MELT_SECONDS = .32f

/**
 * The megaphone coach. Purely a picture: whatever he expresses is also written on the screen,
 * so screen readers skip him. Give it a width or a height, the shape follows.
 */
@Composable
fun Coach(mood: CoachMood, look: CoachLook, modifier: Modifier = Modifier) {
    val parts = remember { CoachParts() }
    val moving = remember { ValueAnimator.areAnimatorsEnabled() }
    var shown by remember { mutableStateOf(mood) }
    var from by remember { mutableStateOf<CoachPose?>(null) }
    var time by remember { mutableFloatStateOf(mood.stillAt) }

    fun poseNow(): CoachPose {
        val pose = shown.pose(time)
        return from?.let { mix(it, pose, FastOutSlowInEasing.transform((time / MELT_SECONDS).coerceAtMost(1f))) } ?: pose
    }

    LaunchedEffect(mood, moving) {
        if (!moving) {
            shown = mood
            time = mood.stillAt
            return@LaunchedEffect
        }
        if (mood != shown) {
            from = poseNow()
            shown = mood
            time = 0f
        }
        val start = withFrameNanos { it } - (time * 1e9f).toLong()
        while (true) withFrameNanos { time = (it - start) / 1e9f }
    }

    // The clock is read only while drawing: a frame repaints the coach, nothing is laid out again.
    Canvas(modifier.aspectRatio(WIDTH / HEIGHT)) {
        val unit = size.width / WIDTH
        if (unit == 0f) return@Canvas // no room for him, on a small window with the keyboard open
        parts.fit(unit)
        withTransform({
            scale(unit, unit, Offset.Zero)
            translate(LEFT, TOP)
        }) { draw(poseNow(), time, look, parts) }
    }
}

/**
 * His shapes in real pixels. Android 9 draws a path at the size it was written in and stretches the
 * picture, which leaves soft edges; so the paths are stretched first and drawn as they are.
 */
private class CoachParts {
    /** Pixels in one unit of the drawing. */
    var unit = 1f
        private set
    private val toPixels = Matrix()
    private val drawn = mutableListOf<Pair<Path, Path>>()
    val line = Path()
    val shoe = path("M-9 6V-4Q-8-10 0-10Q6-10 9-5Q20-3 23 6Z")
    val sole = path("M-10 4H24Q25 11 19 11H-6Q-11 11-10 4Z")
    val laces = path("M3-7L7-2M8-6L12-1")
    val horn = path("M132 58Q172 44 204 24Q222 92 204 160Q172 140 132 126Z")
    val hornShade = path("M132 110Q172 122 210 134Q208 149 204 160Q172 140 132 126Z")
    val hornInside = path(Path().apply { addOval(oval(207f, 92f, 14.5f, 62f)) })
    val body = path("M78 40Q112 32 140 46Q146 92 140 138Q110 152 74 146Q38 138 38 92Q38 48 78 40Z")
    val bodyShade = path("M30 112Q88 130 150 114V160H30Z")
    val collar = path("M134 45Q143 47 143 54Q148 92 143 130Q142 137 134 139Q143 92 134 45Z")
    val drop = path("M0-9Q7 0 6 4A6 6 0 1 1-6 4Q-7 0 0-9Z")
    val capBack = path("M50 54Q56 16 90 14Q52 24 40 52Q32 70 18 80Q20 40 50 24Q40 38 50 54Z")
    val cap = path("M50 54Q56 16 96 14Q130 16 134 46Q92 32 50 54Z")
    val capHem = path("M50 54Q92 32 134 47")
    val cord = path("M42 116Q92 158 140 122")
    val whistle = path("M86 139H116V149H101A12 12 0 1 1 86 139Z")
    val whistleTip = path("M106 139H116V149H106Z")
    val leftEye = Path()
    val rightEye = Path()

    private fun path(data: String) = path(PathParser().parsePathString(data).toPath())

    private fun path(units: Path) = Path().also {
        it.addPath(units)
        drawn += units to it
    }

    /** Called before every frame; there is something to do only when his size has changed. */
    fun fit(pixels: Float) {
        if (pixels == unit) return
        unit = pixels
        toPixels.reset()
        toPixels.scale(pixels, pixels)
        drawn.forEach { (units, path) ->
            path.rewind()
            path.addPath(units)
            path.transform(toPixels)
        }
    }

    /** A shape that is different in every frame. */
    inline fun moving(path: Path, shape: Path.() -> Unit): Path {
        path.rewind()
        path.shape()
        path.transform(toPixels)
        return path
    }
}

private val Coral = Color(0xFFFF6B4A)
private val CoralLight = Color(0xFFFF8F72)
private val CoralDark = Color(0xFFE24E33)
private val Ink = Color(0xFF2A1E3F)
private val Maroon = Color(0xFF7A1E2C)
private val MaroonDark = Color(0xFF561220)
private val Tongue = Color(0xFFFF8D7A)
private val Blush = Color(0xFFFFB59F)
private val Sky = Color(0xFF8FD3F4)
private val SkyDark = Color(0xFF5DB4DE)
private val Glow = Color(0xFFFFDF8C)
private val Shadow = Color(0x29000000)

private fun oval(x: Float, y: Float, rx: Float, ry: Float) =
    androidx.compose.ui.geometry.Rect(x - rx, y - ry, x + rx, y + ry)

private fun DrawScope.oval(color: Color, x: Float, y: Float, rx: Float, ry: Float, alpha: Float = 1f) =
    drawOval(color, Offset(x - rx, y - ry), Size(rx * 2, ry * 2), alpha)

private inline fun DrawScope.inPixels(parts: CoachParts, draw: DrawScope.() -> Unit) =
    scale(1f / parts.unit, Offset.Zero, draw)

private fun DrawScope.fill(parts: CoachParts, path: Path, color: Color, alpha: Float = 1f) =
    inPixels(parts) { drawPath(path, color, alpha) }

private fun DrawScope.stroke(parts: CoachParts, path: Path, color: Color, width: Float, alpha: Float = 1f) = inPixels(parts) {
    drawPath(path, color, alpha, Stroke(width * parts.unit, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private inline fun DrawScope.inside(parts: CoachParts, path: Path, draw: DrawScope.() -> Unit) = inPixels(parts) {
    clipPath(path) { scale(parts.unit, Offset.Zero, draw) }
}

private fun DrawScope.draw(pose: CoachPose, time: Float, look: CoachLook, parts: CoachParts) {
    val near = 1f + pose.jump / 90f
    oval(Shadow, 106f, 229f, 52f * near, 6f * near)
    translate(0f, pose.jump) {
        leg(92f, pose.leftFoot, mirrored = true, look, parts)
        leg(120f, pose.rightFoot, mirrored = false, look, parts)
        scale(2f - pose.squash, pose.squash, Offset(106f, 176f)) {
            arm(Offset(62f, 132f), pose.leftElbow, pose.leftHand, look, parts)
            rotate(pose.headTurn, Offset(106f, 150f)) {
                translate(0f, pose.headDrop) { head(pose, time, look, parts) }
            }
            arm(Offset(140f, 140f), pose.rightElbow, pose.rightHand, look, parts)
            if (pose.snore > 0f) snore(pose.snore, time, parts)
        }
    }
}

private fun DrawScope.leg(hip: Float, foot: Offset, mirrored: Boolean, look: CoachLook, parts: CoachParts) {
    val knee = (hip + foot.x) / 2 + if (mirrored) -3f else 3f
    val line = parts.moving(parts.line) {
        moveTo(hip, 150f)
        quadraticTo(knee, 186f, foot.x, 214f - foot.y)
    }
    stroke(parts, line, look.limbs, 10f)
    withTransform({
        translate(foot.x, 218f - foot.y)
        scale(if (mirrored) -1f else 1f, 1f, Offset.Zero)
    }) {
        fill(parts, parts.shoe, Color.White)
        fill(parts, parts.sole, Sky)
        stroke(parts, parts.laces, Coral, 2.4f)
    }
}

private fun DrawScope.arm(shoulder: Offset, elbow: Offset, hand: Offset, look: CoachLook, parts: CoachParts) {
    val line = parts.moving(parts.line) {
        moveTo(shoulder.x, shoulder.y)
        quadraticTo(elbow.x, elbow.y, hand.x, hand.y)
    }
    stroke(parts, line, look.limbs, 10f)
    drawCircle(look.limbs, 9f, hand)
}

private fun DrawScope.head(pose: CoachPose, time: Float, look: CoachLook, parts: CoachParts) {
    if (pose.waves > 0f) soundWaves(pose.waves, time, parts)
    scale(pose.horn, pose.horn, Offset(136f, 92f)) {
        fill(parts, parts.horn, look.horn)
        fill(parts, parts.hornShade, look.hornShade)
        oval(look.hornRim, 206f, 92f, 20f, 70f)
        fill(parts, parts.hornInside, Maroon)
        inside(parts, parts.hornInside) {
            oval(MaroonDark, 200f, 92f, 10f, 48f)
            oval(Tongue, 208f, 146f - 26f * pose.shout, 10f, 30f)
        }
    }
    fill(parts, parts.body, Coral)
    inside(parts, parts.body) {
        fill(parts, parts.bodyShade, CoralDark)
        rotate(-18f, Offset(74f, 56f)) { oval(CoralLight, 74f, 56f, 24f, 8f) }
    }
    fill(parts, parts.collar, Ink)
    if (pose.cheeks > 0f) {
        oval(Blush, 60f, 106f, 8f, 5f, pose.cheeks * .55f)
        oval(Blush, 124f, 106f, 8f, 5f, pose.cheeks * .55f)
    }
    eye(78f, 86f, pose, parts.leftEye, parts)
    eye(112f, 84f, pose, parts.rightEye, parts)
    if (pose.brows > 0f) {
        brow(77f, 62f + pose.browDrop, pose.leftBrow, pose.brows)
        brow(113f, 60f + pose.browDrop, pose.rightBrow, pose.brows)
    }
    if (pose.sweat > 0f) {
        val fall = (time / 1.6f) % 1f
        translate(48f, 54f + fall * 26f) { fill(parts, parts.drop, Sky, pose.sweat * sin(PI.toFloat() * fall)) }
    }
    if (pose.nightCap > 0f) {
        val alpha = pose.nightCap
        fill(parts, parts.capBack, SkyDark, alpha)
        fill(parts, parts.cap, Sky, alpha)
        drawCircle(Color.White, 9f, Offset(18f, 80f), alpha)
        stroke(parts, parts.capHem, Color.White, 9f, alpha)
    }
    stroke(parts, parts.cord, Ink, 4f)
    rotate(4f * swing(time, 1.3f) - pose.headTurn * .8f, Offset(92f, 140f)) {
        fill(parts, parts.whistle, Sky)
        fill(parts, parts.whistleTip, SkyDark)
        drawCircle(Ink, 4.4f, Offset(90f, 151f))
    }
}

private fun DrawScope.eye(x: Float, y: Float, pose: CoachPose, white: Path, parts: CoachParts) {
    if (pose.eyes > .12f) {
        parts.moving(white) { addOval(oval(x, y, 13.5f, 17f * pose.eyes)) }
        fill(parts, white, Color.White)
        inside(parts, white) {
            val pupil = Offset(x, y) + pose.look
            drawCircle(Ink, 7.4f, pupil)
            drawCircle(Color.White, 2.3f, pupil + Offset(2.6f, -2.8f))
        }
    } else {
        val line = parts.moving(parts.line) {
            moveTo(x - 12f, y + 4f * pose.smile)
            quadraticTo(x, y - 13f * pose.smile, x + 12f, y + 4f * pose.smile)
        }
        stroke(parts, line, Ink, 6f)
    }
}

private fun DrawScope.brow(x: Float, y: Float, tilt: Float, alpha: Float) = rotate(tilt, Offset(x, y)) {
    drawLine(Ink, Offset(x - 13f, y), Offset(x + 13f, y), 7f, StrokeCap.Round, alpha = alpha)
}

private fun DrawScope.soundWaves(alpha: Float, time: Float, parts: CoachParts) = repeat(3) { i ->
    val way = (time / .78f + i / 3f) % 1f
    val x = 222f + way * 16f
    val reach = 16f + way * 30f
    val line = parts.moving(parts.line) {
        moveTo(x, 92f - reach)
        quadraticTo(x + reach * .55f, 92f, x, 92f + reach)
    }
    stroke(parts, line, Glow, 5f, alpha * sin(PI.toFloat() * way) * .9f)
}

private fun DrawScope.snore(alpha: Float, time: Float, parts: CoachParts) = repeat(3) { i ->
    val way = (time / 3.6f + i / 3f) % 1f
    val half = (7f + way * 9f) / 2
    val x = 206f + way * 22f + 5f * swing(time, 2.1f, i / 3f)
    val y = 74f - way * 62f
    val line = parts.moving(parts.line) {
        moveTo(x - half, y - half)
        lineTo(x + half, y - half)
        lineTo(x - half, y + half)
        lineTo(x + half, y + half)
    }
    stroke(parts, line, Glow, 3.6f, alpha * sin(PI.toFloat() * way))
}
