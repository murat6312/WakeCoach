package com.mehmetmetintekin.gorevlialarm.ui.reliability

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.mehmetmetintekin.gorevlialarm.R
import com.mehmetmetintekin.gorevlialarm.data.Alarm
import com.mehmetmetintekin.gorevlialarm.reliability.CheckId
import com.mehmetmetintekin.gorevlialarm.reliability.CheckStatus
import com.mehmetmetintekin.gorevlialarm.reliability.GuideStep
import com.mehmetmetintekin.gorevlialarm.reliability.PhoneBrand
import com.mehmetmetintekin.gorevlialarm.reliability.ReliabilityCheck
import com.mehmetmetintekin.gorevlialarm.reliability.ReliabilityChecker
import com.mehmetmetintekin.gorevlialarm.ui.checkAdvice
import com.mehmetmetintekin.gorevlialarm.ui.checkLabel
import com.mehmetmetintekin.gorevlialarm.ui.parts.Group
import com.mehmetmetintekin.gorevlialarm.ui.parts.QuietButton
import com.mehmetmetintekin.gorevlialarm.ui.theme.Palette
import com.mehmetmetintekin.gorevlialarm.ui.theme.good
import kotlinx.coroutines.launch

/** Runs the checks again whenever the window gets the focus back: settings, quick settings. */
@Composable
fun rememberChecks(checker: ReliabilityChecker, alarms: List<Alarm>): List<ReliabilityCheck> {
    val focused = LocalWindowInfo.current.isWindowFocused
    return remember(focused, alarms) { checker.runChecks(alarms) }
}

/** Every check with its state, what it means and the way to the right settings page. */
@Composable
fun ReliabilityChecks(checks: List<ReliabilityCheck>, onOpen: (CheckId) -> Unit) = Group {
    // Android asks for this permission only a few times. After our one request the button
    // must lead to the settings instead of doing nothing.
    var asked by rememberSaveable { mutableStateOf(false) }
    val askForNotifications =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    for (check in checks) {
        CheckRow(
            check,
            onFix = {
                if (check.id == CheckId.NOTIFICATIONS && Build.VERSION.SDK_INT >= 33 && !asked) {
                    asked = true
                    askForNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    onOpen(check.id)
                }
            },
        )
    }
}

@Composable
private fun CheckRow(check: ReliabilityCheck, onFix: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val ok = check.status == CheckStatus.OK
    val (back, front) = when (check.status) {
        CheckStatus.OK -> colors.secondaryContainer to colors.onSecondaryContainer
        CheckStatus.BLOCKING, CheckStatus.WARNING -> colors.errorContainer to colors.onErrorContainer
        CheckStatus.RECOMMENDED, CheckStatus.CHECK_YOURSELF -> colors.tertiaryContainer to colors.onTertiaryContainer
    }
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(back), contentAlignment = Alignment.Center) {
            Icon(painterResource(checkIcon(check.id)), contentDescription = null, tint = front) // the text says the same
        }
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(stringResource(checkLabel(check)), style = MaterialTheme.typography.bodyLarge)
            if (!ok) {
                Text(stringResource(checkAdvice(check.id)), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
        }
        when {
            ok -> Icon(painterResource(R.drawable.ic_check), null, Modifier.padding(end = 8.dp), tint = colors.good)
            check.id != CheckId.PHONE_BRAND -> FilledTonalButton(onFix) {
                Text(stringResource(R.string.reliability_open), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

private fun checkIcon(id: CheckId): Int = when (id) {
    CheckId.NOTIFICATIONS -> R.drawable.ic_bell
    CheckId.FULL_SCREEN -> R.drawable.ic_fullscreen
    CheckId.EXACT_ALARM -> R.drawable.ic_clock
    CheckId.DO_NOT_DISTURB -> R.drawable.ic_dnd
    CheckId.ALARM_VOLUME -> R.drawable.ic_volume
    CheckId.BATTERY -> R.drawable.ic_battery
    CheckId.PHONE_BRAND -> R.drawable.ic_phone
}

/** The steps this brand needs, which no app can check or do for the user. */
@Composable
fun BrandGuide(brand: PhoneBrand, onOpenAppSettings: () -> Unit) = Group(brand.title) {
    stringArrayResource(brand.steps).zip(brand.pictures).forEachIndexed { index, (step, picture) ->
        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            GuidePicture(picture)
            Text("${index + 1}. $step", Modifier.weight(1f).padding(start = 16.dp), style = MaterialTheme.typography.bodyLarge)
        }
    }
    Text(
        stringResource(R.string.brand_menu_note), Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    QuietButton(stringResource(R.string.open_app_settings), onOpenAppSettings, Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
}

/** A small phone showing the one thing to touch. A sketch: every brand's pages look different. */
@Composable
private fun GuidePicture(step: GuideStep) = Canvas(Modifier.size(76.dp, 92.dp)) {
    val u = size.width / 76f
    fun bar(x: Float, y: Float, w: Float, h: Float, color: Color, r: Float = h / 2) =
        drawRoundRect(color, Offset(x * u, y * u), Size(w * u, h * u), CornerRadius(r * u))
    fun line(x1: Float, y1: Float, x2: Float, y2: Float, color: Color, w: Float) =
        drawLine(color, Offset(x1 * u, y1 * u), Offset(x2 * u, y2 * u), w * u, StrokeCap.Round)
    fun disc(x: Float, y: Float, r: Float, color: Color) = drawCircle(color, r * u, Offset(x * u, y * u))

    val grey = Color(0xFFE3CDAE)
    bar(6f, 0f, 64f, 92f, Palette.Night, 13f)
    bar(10f, 4f, 56f, 84f, Palette.Cream, 9.5f)
    if (step == GuideStep.LOCK) {
        // The app's card among the recent ones, with a padlock on it.
        bar(4f, 22f, 12f, 48f, grey, 4f)
        bar(60f, 22f, 12f, 48f, grey, 4f)
        bar(20f, 16f, 36f, 58f, Color.White, 7f)
        bar(20f, 16f, 36f, 13f, Palette.Sun, 6f)
        drawArc(
            Palette.Ink, 180f, 180f, false, Offset(32.5f * u, 38f * u), Size(11f * u, 14f * u),
            style = Stroke(3f * u, cap = StrokeCap.Round),
        )
        bar(29f, 45f, 18f, 15f, Palette.Coral, 4f)
        disc(38f, 52f, 2.2f, Color.White)
        return@Canvas
    }
    bar(16f, 12f, 24f, 5f, Palette.Ink)
    for (y in listOf(25f, 73f)) {
        disc(19f, y + 2.5f, 3.5f, grey)
        bar(26f, y, if (y < 30) 28f else 20f, 5f, grey)
    }
    bar(12f, 37f, 52f, 29f, Color.White, 9f)
    disc(20f, 51.5f, 4f, Palette.Sun)
    val y = 51.5f
    when (step) {
        GuideStep.MENU -> {
            bar(28f, 49f, 20f, 5f, Palette.Ink)
            line(54f, y - 4.5f, 58.5f, y, Palette.Coral, 3.2f)
            line(58.5f, y, 54f, y + 4.5f, Palette.Coral, 3.2f)
        }
        GuideStep.TURN_ON, GuideStep.TURN_OFF -> {
            val on = step == GuideStep.TURN_ON
            bar(27f, 49f, 11f, 5f, Palette.Ink)
            bar(41f, 45.5f, 20f, 12f, if (on) Palette.Coral else Color(0xFFB9A9A0))
            disc(if (on) 55f else 47f, y, 4.4f, Color.White)
        }
        GuideStep.CHOOSE -> {
            bar(28f, 49f, 18f, 5f, Palette.Ink)
            disc(55.5f, y, 6f, Palette.Coral)
            disc(55.5f, y, 3.8f, Color.White)
            disc(55.5f, y, 2.3f, Palette.Coral)
        }
        GuideStep.TAKE_OUT, GuideStep.PUT_IN -> {
            bar(28f, 49f, 18f, 5f, Palette.Ink)
            disc(55.5f, y, 6.5f, Palette.Coral)
            line(52.5f, y, 58.5f, y, Color.White, 2.4f)
            if (step == GuideStep.PUT_IN) line(55.5f, y - 3f, 55.5f, y + 3f, Color.White, 2.4f)
        }
        GuideStep.LOCK -> Unit
    }
}
