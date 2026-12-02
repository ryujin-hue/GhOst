package dev.ghost.app

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
class MainActivity : FragmentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val rootViewModel: RootViewModel = hiltViewModel()
            val settings by rootViewModel.settings.collectAsStateWithLifecycle()
            val lockState by rootViewModel.lockState.collectAsStateWithLifecycle()

            val darkTheme = when (settings.theme) {
                dev.ghost.core.datastore.ThemeMode.DARK -> true
                dev.ghost.core.datastore.ThemeMode.LIGHT -> false
                dev.ghost.core.datastore.ThemeMode.SYSTEM ->
                    androidx.compose.foundation.isSystemInDarkTheme()
            }

            GhostTheme(darkTheme = darkTheme) {
                if (lockState.locked) {
                    LockScreen(viewModel = rootViewModel)
                } else {
                    GhostApp()
                }
            }

            LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
                rootViewModel.onAppBackgrounded()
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
        composable(Routes.SETTINGS) {
            SettingsScreen(
                versionName = BuildConfig.VERSION_NAME,
                versionCode = BuildConfig.VERSION_CODE
            )
        }
        composable(Routes.NOTIFICATIONS) { NotificationsScreen() }
    }
}
