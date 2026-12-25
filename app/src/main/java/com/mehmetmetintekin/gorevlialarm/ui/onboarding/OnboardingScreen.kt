package com.mehmetmetintekin.gorevlialarm.ui.onboarding

import android.net.Uri
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mehmetmetintekin.gorevlialarm.AppContainer
import com.mehmetmetintekin.gorevlialarm.R
import com.mehmetmetintekin.gorevlialarm.data.AppPrefs
import com.mehmetmetintekin.gorevlialarm.data.SoundPack
import com.mehmetmetintekin.gorevlialarm.data.rawResId
import com.mehmetmetintekin.gorevlialarm.reliability.CheckId
import com.mehmetmetintekin.gorevlialarm.reliability.CheckStatus
import com.mehmetmetintekin.gorevlialarm.reliability.ReliabilityChecker
import com.mehmetmetintekin.gorevlialarm.ui.WORKDAYS
import com.mehmetmetintekin.gorevlialarm.ui.coach.Coach
import com.mehmetmetintekin.gorevlialarm.ui.coach.CoachLook
import com.mehmetmetintekin.gorevlialarm.ui.coach.CoachMood
import com.mehmetmetintekin.gorevlialarm.ui.dayText
import com.mehmetmetintekin.gorevlialarm.ui.edit.rememberSoundPreview
import com.mehmetmetintekin.gorevlialarm.ui.parts.BigButton
import com.mehmetmetintekin.gorevlialarm.ui.parts.ChoiceRow
import com.mehmetmetintekin.gorevlialarm.ui.parts.PAGE_WIDTH
import com.mehmetmetintekin.gorevlialarm.ui.parts.QuietButton
import com.mehmetmetintekin.gorevlialarm.ui.parts.SpeechBubble
import com.mehmetmetintekin.gorevlialarm.ui.parts.accented
import com.mehmetmetintekin.gorevlialarm.ui.parts.rememberNow
import com.mehmetmetintekin.gorevlialarm.ui.reliability.BrandGuide
import com.mehmetmetintekin.gorevlialarm.ui.reliability.ReliabilityChecks
import com.mehmetmetintekin.gorevlialarm.ui.reliability.rememberChecks
import com.mehmetmetintekin.gorevlialarm.ui.theme.Palette
import com.mehmetmetintekin.gorevlialarm.ui.timeText
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private const val STEPS = 4

/** Meet the coach, choose a time, let him ring, try him. Ends with a first alarm that is on. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingScreen(container: AppContainer) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // Saveable: leaving for system Settings (or rotating) must not restart onboarding.
    var step by rememberSaveable { mutableIntStateOf(0) }
    var firstId by rememberSaveable { mutableStateOf<Int?>(null) }
    var days by rememberSaveable { mutableStateOf(WORKDAYS.toList()) }
    val time = rememberTimePickerState(7, 0, DateFormat.is24HourFormat(context))
    BackHandler(step > 0) { step -= 1 }

    val alarms by container.alarmStore.alarms.collectAsState()
    val checker = remember { ReliabilityChecker(context.applicationContext) }
    val checks = rememberChecks(checker, alarms)
    val ready = checks.none { it.status == CheckStatus.BLOCKING || it.status == CheckStatus.WARNING }
    val preview = rememberSoundPreview()

    val line = stringResource(
        when (step) {
            0 -> R.string.meet_line
            1 -> R.string.time_line
            2 -> if (ready) R.string.checks_line_ready else R.string.checks_line
            else -> R.string.trial_offer
        }
    )
    val mood = when {
        preview.playing != null -> CoachMood.YELLING
        step == 2 -> if (ready) CoachMood.PROUD else CoachMood.WORRIED
        step == 1 -> CoachMood.WATCHING
        else -> CoachMood.WAVING
    }

    Stage(
        mood, line, step,
        button = stringResource(if (step == STEPS - 1) R.string.finish_button else R.string.continue_button),
        onButton = {
            preview.stop()
            when (step) {
                1 -> {
                    // Saved at once: coming back to this page changes the same alarm.
                    val id = firstId ?: container.alarmStore.nextId().also { firstId = it }
                    container.engine.save(AppPrefs.NEW_ALARM.copy(id = id, hour = time.hour, minute = time.minute, repeatDays = days.toSet()))
                    step = 2
                }
                STEPS - 1 -> scope.launch { container.prefs.setOnboardingCompleted() }
                else -> step += 1
            }
        },
    ) {
        when (step) {
            0 -> {
                Text(stringResource(R.string.onboarding_welcome_title), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
                Text(
                    stringResource(R.string.onboarding_welcome_body), Modifier.padding(top = 8.dp, bottom = 16.dp),
                    style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                QuietButton(
                    stringResource(if (preview.playing != null) R.string.preview_stop else R.string.hear_coach),
                    { preview.toggle(SoundPack.COACH, Uri.parse("android.resource://${context.packageName}/${SoundPack.COACH.rawResId()}")) },
                )
            }
            1 -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                ChoiceRow(
                    listOf(WORKDAYS.toList(), (1..7).toList(), emptyList()), days,
                    { stringResource(if (it.isEmpty()) R.string.one_time else if (it.size == 7) R.string.every_day else R.string.weekdays) },
                    Modifier.padding(bottom = 14.dp),
                ) { days = it }
                TimePicker(time)
            }
            2 -> {
                Text(stringResource(R.string.onboarding_checks_title), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
                Text(
                    stringResource(R.string.onboarding_checks_body), Modifier.padding(top = 4.dp, bottom = 12.dp),
                    style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    ReliabilityChecks(checks, checker::openSettings)
                    checker.brand?.let { brand -> BrandGuide(brand) { checker.openSettings(CheckId.PHONE_BRAND) } }
                }
            }
            else -> {
                TrialCard(container)
                alarms.find { it.id == firstId }?.let { first ->
                    val now = rememberNow()
                    first.nextTriggerAt(now)?.let { at ->
                        Text(
                            stringResource(R.string.first_alarm, dayText(context, at.toLocalDate(), now.toLocalDate()), timeText(context, first)),
                            Modifier.fillMaxWidth().padding(top = 18.dp), textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}

/** The coach on his night stage, the page's business on the sheet below him, or beside him. */
@Composable
private fun Stage(mood: CoachMood, line: String, step: Int, button: String, onButton: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize().background(Palette.Night)) {
        val wide = maxWidth > maxHeight
        val stageHeight = (maxHeight * if (step == 0) .52f else .34f)
        val coach = @Composable { modifier: Modifier ->
            BoxWithConstraints(modifier.padding(horizontal = 20.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
                val both = maxHeight >= 210.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
                if (both) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        SpeechBubble(line, Modifier.widthIn(max = 440.dp).fillMaxWidth())
                        Coach(mood, CoachLook.ON_NIGHT, Modifier.weight(1f, fill = false).widthIn(max = 420.dp).padding(top = 4.dp))
                    }
                } else {
                    Text(
                        accented(line, Palette.Sun), style = MaterialTheme.typography.headlineSmall, color = Palette.Cream, textAlign = TextAlign.Center,
                    )
                }
            }
        }
        val sheet = @Composable { modifier: Modifier, shape: RoundedCornerShape, insets: WindowInsets ->
            Surface(modifier, shape, MaterialTheme.colorScheme.background, MaterialTheme.colorScheme.onBackground) {
                Column(Modifier.windowInsetsPadding(insets).padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    val scroll = rememberSaveable(step, saver = ScrollState.Saver) { ScrollState(0) }
                    Column(
                        Modifier.weight(1f).verticalScroll(scroll).widthIn(max = PAGE_WIDTH).fillMaxWidth().padding(top = 18.dp, bottom = 8.dp),
                        content = content,
                    )
                    Dots(step)
                    BigButton(button, onButton, Modifier.widthIn(max = PAGE_WIDTH).padding(bottom = 14.dp))
                }
            }
        }
        val safe = WindowInsets.safeDrawing
        if (wide) {
            Row {
                coach(Modifier.weight(.8f).fillMaxHeight().windowInsetsPadding(safe.only(WindowInsetsSides.Vertical + WindowInsetsSides.Start)))
                sheet(
                    Modifier.weight(1f).fillMaxHeight().windowInsetsPadding(safe.only(WindowInsetsSides.Top)),
                    RoundedCornerShape(topStart = 36.dp, bottomStart = 36.dp),
                    safe.only(WindowInsetsSides.Bottom + WindowInsetsSides.End),
                )
            }
        } else {
            Column {
                coach(Modifier.fillMaxWidth().height(stageHeight).windowInsetsPadding(safe.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)))
                sheet(Modifier.weight(1f).fillMaxWidth(), RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp), safe.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
            }
        }
    }
}

@Composable
private fun Dots(step: Int) {
    val name = stringResource(R.string.step_of, step + 1, STEPS)
    Row(
        Modifier.padding(vertical = 10.dp).semantics { contentDescription = name },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        repeat(STEPS) { i ->
            val width by animateDpAsState(if (i == step) 26.dp else 9.dp, label = "dot")
            Box(
                Modifier.size(width, 9.dp).clip(CircleShape)
                    .background(if (i == step) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)
            )
        }
    }
}
