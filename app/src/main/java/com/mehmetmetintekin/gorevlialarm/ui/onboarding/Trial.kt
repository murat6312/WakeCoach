package com.mehmetmetintekin.gorevlialarm.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.mehmetmetintekin.gorevlialarm.AppContainer
import com.mehmetmetintekin.gorevlialarm.R
import com.mehmetmetintekin.gorevlialarm.scheduling.AlarmEngine
import com.mehmetmetintekin.gorevlialarm.ui.coach.Coach
import com.mehmetmetintekin.gorevlialarm.ui.coach.CoachMood
import com.mehmetmetintekin.gorevlialarm.ui.parts.Page
import com.mehmetmetintekin.gorevlialarm.ui.parts.QuietButton
import com.mehmetmetintekin.gorevlialarm.ui.parts.SpeechBubble
import com.mehmetmetintekin.gorevlialarm.ui.parts.SwitchRow
import com.mehmetmetintekin.gorevlialarm.ui.parts.coachLookOnPage
import kotlinx.coroutines.delay

/** Try the alarm: what will happen, how loud, and a countdown once it is on its way. */
@Composable
fun TrialCard(container: AppContainer) {
    val session by container.engine.session.collectAsState()
    var ringsAt by rememberSaveable { mutableStateOf<Long?>(null) }
    var quiet by rememberSaveable { mutableStateOf(false) }
    var left by remember { mutableIntStateOf(0) }
    LaunchedEffect(ringsAt) {
        val at = ringsAt ?: return@LaunchedEffect
        while (true) {
            left = ((at - System.currentTimeMillis() + 999) / 1000).toInt()
            if (left < -3) break
            delay(250)
        }
        ringsAt = null
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.onboarding_test_title), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
        Text(stringResource(R.string.onboarding_test_body), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Surface(Modifier.fillMaxWidth(), MaterialTheme.shapes.large, MaterialTheme.colorScheme.surfaceContainer) {
            SwitchRow(stringResource(R.string.trial_quiet), quiet, stringResource(R.string.trial_quiet_note), R.drawable.ic_volume) { quiet = it }
        }
        val waiting = ringsAt != null && session == null
        QuietButton(
            if (waiting) stringResource(R.string.test_alarm_scheduled, left.coerceAtLeast(0)) else stringResource(R.string.schedule_test_alarm),
            onClick = {
                container.trialIsQuiet = quiet
                container.engine.scheduleTestAlarm()
                ringsAt = System.currentTimeMillis() + AlarmEngine.TEST_DELAY_MS
            },
            enabled = !waiting,
        )
    }
}

@Composable
fun TrialScreen(container: AppContainer, onBack: () -> Unit) {
    Page(stringResource(R.string.settings_trial), onBack) {
        SpeechBubble(stringResource(R.string.trial_offer), Modifier.fillMaxWidth(), tail = .5f)
        Coach(CoachMood.WAVING, coachLookOnPage(), Modifier.height(190.dp).align(Alignment.CenterHorizontally))
        TrialCard(container)
    }
}
