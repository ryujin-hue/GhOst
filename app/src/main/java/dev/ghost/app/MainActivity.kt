package dev.ghost.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import dagger.hilt.android.AndroidEntryPoint
import dev.ghost.feature.dashboard.DashboardScreen
import dev.ghost.feature.instances.InstancesScreen
import dev.ghost.feature.notifications.NotificationsScreen
import dev.ghost.feature.settings.SettingsScreen
import dev.ghost.ui.theme.GhostTheme

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GhostTheme {
                GhostApp()
            }
        }
    }
}

object Routes {
    const val DASHBOARD = "dashboard"
    const val INSTANCES = "instances"
    const val SETTINGS = "settings"
    const val NOTIFICATIONS = "notifications"
}

@Composable
fun GhostApp() {
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = Routes.DASHBOARD) {
        composable(Routes.DASHBOARD) {
            DashboardScreen(
                onOpenInstances = { navController.navigate(Routes.INSTANCES) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                onOpenNotifications = { navController.navigate(Routes.NOTIFICATIONS) }
            )
        }
        composable(Routes.INSTANCES) { InstancesScreen() }
        composable(Routes.SETTINGS) { SettingsScreen() }
        composable(Routes.NOTIFICATIONS) { NotificationsScreen() }
    }
}
