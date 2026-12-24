package com.mehmetmetintekin.gorevlialarm.ui.onboarding

import android.Manifest
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.mehmetmetintekin.gorevlialarm.AppContainer
import com.mehmetmetintekin.gorevlialarm.R
import com.mehmetmetintekin.gorevlialarm.reliability.CheckId
import com.mehmetmetintekin.gorevlialarm.reliability.CheckStatus
import com.mehmetmetintekin.gorevlialarm.reliability.ReliabilityChecker
import com.mehmetmetintekin.gorevlialarm.ui.checkLabel
import kotlinx.coroutines.launch

@Composable
fun OnboardingScreen(container: AppContainer) {
    // Saveable: leaving for system Settings (or rotating) must not restart onboarding.
    var step by rememberSaveable { mutableIntStateOf(0) }

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 24.dp, vertical = 16.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            when (step) {
                0 -> WelcomeStep(onContinue = { step = 1 })
                1 -> ChecksStep(onContinue = { step = 2 })
                else -> TestAlarmStep(container)
            }
        }
    }
}

@Composable
private fun WelcomeStep(onContinue: () -> Unit) {
    Text(
        text = stringResource(R.string.onboarding_welcome_title),
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.primary,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(16.dp))
    Text(
        text = stringResource(R.string.onboarding_welcome_body),
        style = MaterialTheme.typography.bodyLarge,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(32.dp))
    Button(onClick = onContinue, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.continue_button))
    }
}

@Composable
private fun ChecksStep(onContinue: () -> Unit) {
    val context = LocalContext.current
    val checker = remember { ReliabilityChecker(context.applicationContext) }
    var checks by remember { mutableStateOf(checker.runChecks()) }
    // Android 13+ permanently denies after the allowed prompts; after our one in-app
    // request the fix button must route to Settings instead of a dead-end re-request.
    var notificationPermissionRequested by rememberSaveable { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { checks = checker.runChecks() }

    // Refresh statuses when the user comes back from a settings screen.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) checks = checker.runChecks()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Text(
        text = stringResource(R.string.onboarding_checks_title),
        style = MaterialTheme.typography.headlineSmall,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(8.dp))
    Text(
        text = stringResource(R.string.onboarding_checks_body),
        style = MaterialTheme.typography.bodyMedium,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(24.dp))

    checks.forEach { check ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = when (check.status) {
                    CheckStatus.OK -> "✅ "
                    CheckStatus.ACTION_NEEDED -> "⚠️ "
                    CheckStatus.MANUAL_CHECK -> "ℹ️ "
                } + stringResource(checkLabel(check)),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
            )
            if (check.status != CheckStatus.OK) {
                TextButton(onClick = {
                    if (check.id == CheckId.NOTIFICATIONS &&
                        Build.VERSION.SDK_INT >= 33 &&
                        !notificationPermissionRequested
                    ) {
                        notificationPermissionRequested = true
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        runCatching {
                            context.startActivity(
                                checker.settingsIntent(check.id)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    }
                }) {
                    Text(stringResource(R.string.reliability_open))
                }
            }
        }
    }
    if (checks.any { it.id == CheckId.OEM_AUTOSTART && it.status == CheckStatus.MANUAL_CHECK }) {
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.oem_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
            textAlign = TextAlign.Center,
        )
    }

    Spacer(Modifier.height(32.dp))
    Button(onClick = onContinue, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.continue_button))
    }
}

@Composable
private fun TestAlarmStep(container: AppContainer) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    Text(
        text = stringResource(R.string.onboarding_test_title),
        style = MaterialTheme.typography.headlineSmall,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(8.dp))
    Text(
        text = stringResource(R.string.onboarding_test_body),
        style = MaterialTheme.typography.bodyMedium,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(32.dp))
    OutlinedButton(
        onClick = {
            container.alarmScheduler.scheduleTestAlarm(delaySeconds = 15)
            Toast.makeText(context, R.string.test_alarm_scheduled, Toast.LENGTH_LONG).show()
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(stringResource(R.string.schedule_test_alarm))
    }
    Spacer(Modifier.height(12.dp))
    Button(
        onClick = {
            scope.launch { container.alarmRepository.setOnboardingCompleted() }
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(stringResource(R.string.finish_button))
    }
}
