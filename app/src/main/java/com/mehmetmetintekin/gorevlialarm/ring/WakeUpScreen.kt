package com.mehmetmetintekin.gorevlialarm.ring

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mehmetmetintekin.gorevlialarm.R
import com.mehmetmetintekin.gorevlialarm.scheduling.AlarmEngine
import com.mehmetmetintekin.gorevlialarm.scheduling.WakeUp
import com.mehmetmetintekin.gorevlialarm.ui.coach.Coach
import com.mehmetmetintekin.gorevlialarm.ui.coach.CoachLook
import com.mehmetmetintekin.gorevlialarm.ui.coach.CoachMood
import com.mehmetmetintekin.gorevlialarm.ui.durationText
import com.mehmetmetintekin.gorevlialarm.ui.parts.BigButton
import com.mehmetmetintekin.gorevlialarm.ui.parts.SpeechBubble
import com.mehmetmetintekin.gorevlialarm.ui.theme.Palette
import com.mehmetmetintekin.gorevlialarm.ui.timeText
import kotlinx.coroutines.delay

@Composable
fun WakeUpScreen(up: WakeUp, checkIsPromised: Boolean, checkIsOn: Boolean, onCheck: (Boolean) -> Unit, onDone: () -> Unit) {
    val context = LocalContext.current
    val trial = up.alarmId == AlarmEngine.TEST_ALARM_ID
    val lines = stringArrayResource(R.array.wake_up_lines)
    val line = if (trial) stringResource(R.string.trial_done_line) else lines[(up.upAt / 86_400_000L % lines.size).toInt()]
    var mood by remember { mutableStateOf(CoachMood.CHEERING) }
    LaunchedEffect(Unit) {
        delay(2_900)
        mood = CoachMood.PROUD
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(Palette.Sun).sunRays(), contentAlignment = Alignment.Center) {
        val wide = maxWidth > maxHeight
        val picture = @Composable { modifier: Modifier ->
            Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                SpeechBubble(line, Modifier.widthIn(max = 420.dp).fillMaxWidth(), tail = .5f)
                Coach(mood, CoachLook.ON_SUN, Modifier.weight(1f, fill = false).heightIn(max = 340.dp).padding(top = 8.dp))
            }
        }
        val words = @Composable {
            Text(
                stringResource(if (trial) R.string.trial_done_title else R.string.wake_up_title),
                style = MaterialTheme.typography.displayMedium, color = Palette.Ink, textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            Row(Modifier.widthIn(max = 420.dp).fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                Fact(timeText(context, up.upAt), stringResource(R.string.fact_up))
                val minutes = ((up.upAt - up.rangAt + 59_999) / 60_000).toInt().coerceAtLeast(1)
                Fact(durationText(context, minutes.toLong()), stringResource(R.string.fact_took))
                if (!trial) Fact(up.streak.toString(), pluralStringResource(R.plurals.fact_streak, up.streak))
            }
            Spacer(Modifier.height(20.dp))
            if (checkIsPromised) {
                Text(stringResource(R.string.check_promised), style = MaterialTheme.typography.bodyLarge, color = Palette.Ink, textAlign = TextAlign.Center)
            } else if (!trial) {
                Row(
                    Modifier.clip(MaterialTheme.shapes.medium).toggleable(checkIsOn, role = Role.Switch, onValueChange = onCheck)
                        .heightIn(min = 56.dp).padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Switch(checkIsOn, onCheckedChange = null)
                    Text(
                        stringResource(R.string.check_me_later), Modifier.padding(start = 12.dp),
                        style = MaterialTheme.typography.bodyLarge, color = Palette.Ink,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            BigButton(stringResource(if (trial) R.string.done_button else R.string.good_morning), onDone, Modifier.widthIn(max = 420.dp))
        }
        val inside = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 24.dp, vertical = 16.dp)
        if (wide) {
            Row(inside, horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
                picture(Modifier.weight(1f).fillMaxHeight())
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) { words() }
            }
        } else {
            val most = maxHeight * .72f
            Column(inside, horizontalAlignment = Alignment.CenterHorizontally) {
                picture(Modifier.weight(1f).fillMaxWidth())
                Column(
                    Modifier.fillMaxWidth().heightIn(max = most).verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) { words() }
            }
        }
    }
}

@Composable
private fun RowScope.Fact(value: String, name: String) {
    Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.headlineMedium, color = Palette.Ink, textAlign = TextAlign.Center)
        Text(name, style = MaterialTheme.typography.bodyMedium, color = Palette.Ink, textAlign = TextAlign.Center)
    }
}

/** A slow sunrise behind the coach. */
@Composable
private fun Modifier.sunRays(): Modifier {
    val turn = rememberInfiniteTransition(label = "sun").animateFloat(
        0f, 360f / RAYS, infiniteRepeatable(tween(9_000, easing = LinearEasing)), label = "sun",
    )
    val ray = remember { Path() }
    return drawBehind {
        val centre = Offset(size.width / 2, size.height * .38f)
        val reach = size.maxDimension
        val half = Math.toRadians(360.0 / RAYS / 4).toFloat()
        repeat(RAYS) { i ->
            rotate(turn.value + i * 360f / RAYS, centre) {
                ray.rewind()
                ray.moveTo(centre.x, centre.y)
                ray.lineTo(centre.x + reach, centre.y - reach * half)
                ray.lineTo(centre.x + reach, centre.y + reach * half)
                ray.close()
                drawPath(ray, Color(0xFFFFD46E))
            }
        }
    }
}

private const val RAYS = 14
