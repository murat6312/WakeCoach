package com.mehmetmetintekin.gorevlialarm

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewTreeObserver
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.mehmetmetintekin.gorevlialarm.data.ThemeChoice
import com.mehmetmetintekin.gorevlialarm.ring.RingActivity
import com.mehmetmetintekin.gorevlialarm.ui.edit.AlarmEditScreen
import com.mehmetmetintekin.gorevlialarm.ui.edit.DefaultsScreen
import com.mehmetmetintekin.gorevlialarm.ui.list.AlarmListScreen
import com.mehmetmetintekin.gorevlialarm.ui.onboarding.OnboardingScreen
import com.mehmetmetintekin.gorevlialarm.ui.onboarding.TrialScreen
import com.mehmetmetintekin.gorevlialarm.ui.parts.SystemBars
import com.mehmetmetintekin.gorevlialarm.ui.reliability.ReliabilityScreen
import com.mehmetmetintekin.gorevlialarm.ui.settings.LegalScreen
import com.mehmetmetintekin.gorevlialarm.ui.settings.LicencesScreen
import com.mehmetmetintekin.gorevlialarm.ui.settings.SettingsScreen
import com.mehmetmetintekin.gorevlialarm.ui.theme.WakeCoachTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val container by lazy { WakeCoachApp.container(this) }

    /** Another app asked for an alarm without naming a time. */
    private var newAlarm by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // The start screen has done its work; behind the pages it would only shine through.
        window.setBackgroundDrawableResource(R.color.page)
        if (savedInstanceState == null) {
            newAlarm = intent.getBooleanExtra(EXTRA_NEW_ALARM, false)
            // No half-finished alarm can be open now, so every sound in use is known.
            lifecycleScope.launch { container.cleanSounds() }
        }
        keepStartScreen { container.theme.value == null || container.onboardingDone.value == null }
        setContent {
            val theme by container.theme.collectAsState()
            val onboardingDone by container.onboardingDone.collectAsState()
            val dark = when (theme) {
                null -> return@setContent // still being read, see keepStartScreen
                ThemeChoice.SYSTEM -> isSystemInDarkTheme()
                ThemeChoice.LIGHT -> false
                ThemeChoice.DARK -> true
            }
            WakeCoachTheme(dark) {
                when (onboardingDone) {
                    null -> Unit
                    false -> {
                        SystemBars(darkTop = true, darkBottom = dark)
                        OnboardingScreen(container)
                    }
                    true -> {
                        SystemBars(dark)
                        Pages(container, newAlarm) { newAlarm = false }
                    }
                }
            }
        }
    }

    /** As long as nothing is drawn, the system leaves the start screen up instead of an empty page. */
    private fun keepStartScreen(needed: () -> Boolean) {
        val content = findViewById<View>(android.R.id.content)
        content.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                if (needed()) return false
                content.viewTreeObserver.removeOnPreDrawListener(this)
                return true
            }
        })
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(EXTRA_NEW_ALARM, false)) newAlarm = true
    }

    override fun onStart() {
        super.onStart()
        val engine = container.engine
        // Whoever opens the app after the question is awake.
        engine.wakeCheck.value?.let { if (System.currentTimeMillis() >= it.askAt) engine.awake() }
        container.evening.noticed()
        // The list shows saved state, but the system can drop registrations behind our back
        // (force stop, OEM "deep sleep" lists, a backup restored onto a new phone). Every
        // time the app comes to the front, make sure each alarm shown as "on" really is set.
        engine.restore()
        // An alarm that is ringing, or resting between two rounds, always comes first: this is
        // the only way to it when notifications are off or the ring screen was left.
        if (engine.session.value != null) startActivity(RingActivity.intent(this))
    }

    companion object {
        const val EXTRA_NEW_ALARM = "new_alarm"
    }
}

@Composable
private fun Pages(container: AppContainer, newAlarm: Boolean, onNewAlarmOpened: () -> Unit) {
    val nav = rememberNavController()
    val back = { nav.navigateUp(); Unit }
    // A second tap during the change of pages must not open the page twice.
    fun open(page: String) = nav.navigate(page) { launchSingleTop = true }
    NavHost(
        navController = nav,
        startDestination = "list",
        enterTransition = { slideInHorizontally { it / 4 } + fadeIn() },
        exitTransition = { fadeOut() },
        popEnterTransition = { fadeIn() },
        popExitTransition = { slideOutHorizontally { it / 4 } + fadeOut() },
    ) {
        composable("list") {
            AlarmListScreen(
                container = container,
                onAddAlarm = { open("edit/-1") },
                onEditAlarm = { id -> open("edit/$id") },
                onOpenReliability = { open("reliability") },
                onOpenSettings = { open("settings") },
            )
        }
        composable(
            route = "edit/{alarmId}",
            arguments = listOf(navArgument("alarmId") { type = NavType.IntType }),
        ) { entry ->
            AlarmEditScreen(container, entry.arguments?.getInt("alarmId") ?: -1, onDone = back)
        }
        composable("reliability") { ReliabilityScreen(container, back) }
        composable("settings") { SettingsScreen(container, ::open, back) }
        composable("defaults") { DefaultsScreen(container, back) }
        composable("trial") { TrialScreen(container, back) }
        composable("privacy") { LegalScreen(R.string.privacy_title, R.array.privacy_text, back) }
        composable("terms") { LegalScreen(R.string.terms_title, R.array.terms_text, back) }
        composable("licences") { LicencesScreen(back) }
    }
    LaunchedEffect(newAlarm) {
        if (newAlarm) {
            open("edit/-1")
            onNewAlarmOpened()
        }
    }
}
