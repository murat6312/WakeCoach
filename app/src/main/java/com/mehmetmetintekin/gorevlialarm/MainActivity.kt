package com.mehmetmetintekin.gorevlialarm

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.mehmetmetintekin.gorevlialarm.ui.edit.AlarmEditScreen
import com.mehmetmetintekin.gorevlialarm.ui.list.AlarmListScreen
import com.mehmetmetintekin.gorevlialarm.ui.onboarding.OnboardingScreen
import com.mehmetmetintekin.gorevlialarm.ui.theme.WakeCoachTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = WakeCoachApp.container(this)
        setContent {
            WakeCoachTheme {
                val onboardingDone by container.alarmRepository.onboardingCompleted
                    .collectAsState(initial = null)
                when (onboardingDone) {
                    null -> Unit // DataStore loading; instant in practice
                    false -> OnboardingScreen(container)
                    true -> WakeCoachNavHost(container)
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // The list shows saved state, but the system can drop registrations behind our back
        // (force stop, OEM "deep sleep" lists, a backup restored onto a new phone). Every
        // time the app comes to the front, make sure each alarm shown as "on" really is set.
        val container = WakeCoachApp.container(this)
        lifecycleScope.launch {
            container.alarmScheduler.scheduleAll(container.alarmRepository.getAlarms())
        }
    }
}

@Composable
private fun WakeCoachNavHost(container: AppContainer) {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = "list") {
        composable("list") {
            AlarmListScreen(
                container = container,
                onAddAlarm = { navController.navigate("edit/-1") },
                onEditAlarm = { id -> navController.navigate("edit/$id") },
            )
        }
        composable(
            route = "edit/{alarmId}",
            arguments = listOf(navArgument("alarmId") { type = NavType.IntType }),
        ) { backStackEntry ->
            AlarmEditScreen(
                container = container,
                alarmId = backStackEntry.arguments?.getInt("alarmId") ?: -1,
                onDone = { navController.popBackStack() },
            )
        }
    }
}
