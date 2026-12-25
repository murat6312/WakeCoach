package com.mehmetmetintekin.gorevlialarm.ui.onboarding

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mehmetmetintekin.gorevlialarm.AppContainer
import com.mehmetmetintekin.gorevlialarm.R
import com.mehmetmetintekin.gorevlialarm.reliability.CheckId
import com.mehmetmetintekin.gorevlialarm.reliability.ReliabilityChecker
import com.mehmetmetintekin.gorevlialarm.ui.reliability.BrandGuide
import com.mehmetmetintekin.gorevlialarm.ui.reliability.ReliabilityChecks
import com.mehmetmetintekin.gorevlialarm.ui.reliability.rememberChecks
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

    ReliabilityChecks(rememberChecks(checker, emptyList()), checker::openSettings)
    checker.brand?.let { brand ->
        Spacer(Modifier.height(8.dp))
        BrandGuide(brand) { checker.openSettings(CheckId.PHONE_BRAND) }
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
            container.engine.scheduleTestAlarm()
            Toast.makeText(context, R.string.test_alarm_scheduled, Toast.LENGTH_LONG).show()
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(stringResource(R.string.schedule_test_alarm))
    }
    Spacer(Modifier.height(12.dp))
    Button(
        onClick = {
            scope.launch { container.prefs.setOnboardingCompleted() }
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(stringResource(R.string.finish_button))
    }
}
