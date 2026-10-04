package com.murratek.wakecoach

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.murratek.wakecoach.ui.edit.AlarmEditScreen
import com.murratek.wakecoach.ui.list.AlarmListScreen
import com.murratek.wakecoach.ui.onboarding.OnboardingScreen
import com.murratek.wakecoach.ui.theme.WakeCoachTheme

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
