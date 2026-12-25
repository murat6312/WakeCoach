package com.mehmetmetintekin.gorevlialarm.ui.reliability

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mehmetmetintekin.gorevlialarm.R
import com.mehmetmetintekin.gorevlialarm.data.Alarm
import com.mehmetmetintekin.gorevlialarm.reliability.CheckId
import com.mehmetmetintekin.gorevlialarm.reliability.CheckStatus
import com.mehmetmetintekin.gorevlialarm.reliability.PhoneBrand
import com.mehmetmetintekin.gorevlialarm.reliability.ReliabilityCheck
import com.mehmetmetintekin.gorevlialarm.reliability.ReliabilityChecker
import com.mehmetmetintekin.gorevlialarm.ui.checkAdvice
import com.mehmetmetintekin.gorevlialarm.ui.checkLabel

/** Runs the checks again whenever the window gets the focus back: settings, quick settings. */
@Composable
fun rememberChecks(checker: ReliabilityChecker, alarms: List<Alarm>): List<ReliabilityCheck> {
    val focused = LocalWindowInfo.current.isWindowFocused
    return remember(focused, alarms) { checker.runChecks(alarms) }
}

/** Every check with its state, what it means and the way to the right settings page. */
@Composable
fun ReliabilityChecks(checks: List<ReliabilityCheck>, onOpen: (CheckId) -> Unit) {
    // Android asks for this permission only a few times. After our one request the button
    // must lead to the settings instead of doing nothing.
    var asked by rememberSaveable { mutableStateOf(false) }
    val askForNotifications =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    checks.forEach { check ->
        val ok = check.status == CheckStatus.OK
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = when (check.status) {
                    CheckStatus.OK -> Icons.Default.CheckCircle
                    CheckStatus.BLOCKING, CheckStatus.WARNING -> Icons.Default.Warning
                    CheckStatus.RECOMMENDED, CheckStatus.CHECK_YOURSELF -> Icons.Default.Info
                },
                contentDescription = null, // the text says the same
                tint = when (check.status) {
                    CheckStatus.OK -> MaterialTheme.colorScheme.primary
                    CheckStatus.BLOCKING, CheckStatus.WARNING -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(checkLabel(check)),
                    style = MaterialTheme.typography.bodyLarge,
                )
                if (!ok) {
                    Text(
                        text = stringResource(checkAdvice(check.id)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (!ok && check.id != CheckId.PHONE_BRAND) {
                TextButton(onClick = {
                    if (check.id == CheckId.NOTIFICATIONS && Build.VERSION.SDK_INT >= 33 && !asked) {
                        asked = true
                        askForNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        onOpen(check.id)
                    }
                }) {
                    Text(stringResource(R.string.reliability_open))
                }
            }
        }
    }
}

/** The steps this brand needs, which no app can check or do for the user. */
@Composable
fun BrandGuide(brand: PhoneBrand, onOpenAppSettings: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(brand.title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            stringArrayResource(brand.steps).forEachIndexed { index, step ->
                Row(modifier = Modifier.padding(vertical = 4.dp)) {
                    Text("${index + 1}.", modifier = Modifier.width(24.dp))
                    Text(step, modifier = Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.brand_menu_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onOpenAppSettings) {
                Text(stringResource(R.string.open_app_settings))
            }
        }
    }
}
