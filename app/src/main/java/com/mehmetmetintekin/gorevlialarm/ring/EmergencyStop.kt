package com.mehmetmetintekin.gorevlialarm.ring

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mehmetmetintekin.gorevlialarm.R
import kotlinx.coroutines.delay

private const val HOLD_SECONDS = 30

/**
 * The way out for someone who cannot do the mission: ill, driving, calling for help. Holding
 * for half a minute is too long to do half asleep. A screen reader starts and cancels the
 * same countdown with a double tap.
 */
@Composable
fun EmergencyStop(onBusy: () -> Unit, onStop: () -> Unit) {
    var holding by remember { mutableStateOf(false) }
    var left by remember { mutableIntStateOf(HOLD_SECONDS) }
    LaunchedEffect(holding) {
        left = HOLD_SECONDS
        while (holding) {
            onBusy()
            delay(1_000)
            left -= 1
            if (left == 0) {
                onStop()
                break
            }
        }
    }

    val label = stringResource(R.string.emergency_stop)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                onClick(label) { holding = !holding; true }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown()
                    holding = true
                    waitForUpOrCancellation()
                    holding = false
                }
            }
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = if (holding) stringResource(R.string.emergency_stop_holding, left) else stringResource(R.string.emergency_stop_hint, HOLD_SECONDS),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (holding) {
            // One step a second, drawn as one even movement.
            val done by animateFloatAsState((HOLD_SECONDS - left + 1f) / HOLD_SECONDS, tween(1_000, easing = LinearEasing), label = "hold")
            LinearProgressIndicator(
                progress = { done },
                modifier = Modifier.padding(top = 8.dp).fillMaxWidth(),
            )
        }
    }
}
