package dev.ghost.feature.settings

import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.ghost.core.datastore.ThemeMode
import dev.ghost.core.model.LiveViewQuality

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(viewModel: SettingsViewModel = hiltViewModel()) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current

    Scaffold(
        topBar = { TopAppBar(title = { Text("Tetapan") }) }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)
        ) {
            Text("Tema", style = MaterialTheme.typography.titleSmall)
            androidx.compose.foundation.layout.Row(
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
            ) {
                ThemeMode.entries.forEach { mode ->
                    androidx.compose.material3.FilterChip(
                        selected = settings.theme == mode,
                        onClick = { viewModel.setTheme(mode) },
                        label = { Text(mode.name) }
                    )
                }
            }

            Text("Kualiti Live View", style = MaterialTheme.typography.titleSmall)
            androidx.compose.foundation.layout.Row(
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
            ) {
                LiveViewQuality.entries.forEach { quality ->
                    androidx.compose.material3.FilterChip(
                        selected = settings.liveViewQuality == quality,
                        onClick = { viewModel.setLiveViewQuality(quality) },
                        label = { Text(quality.label) }
                    )
                }
            }

            androidx.compose.foundation.layout.Row(
                modifier = Modifier.padding(vertical = 8.dp)
            ) {
                Switch(
                    checked = settings.notificationPrivacyMode,
                    onCheckedChange = viewModel::setNotificationPrivacyMode
                )
                Text(
                    " Notification Privacy Mode",
                    modifier = Modifier.padding(top = 12.dp)
                )
            }

            androidx.compose.foundation.layout.Row(
                modifier = Modifier.padding(vertical = 8.dp)
            ) {
                Switch(
                    checked = settings.pauseLiveViewInBackground,
                    onCheckedChange = viewModel::setPauseLiveViewInBackground
                )
                Text(
                    " Jeda rendering Live View di latar",
                    modifier = Modifier.padding(top = 12.dp)
                )
            }

            OutlinedButton(
                onClick = {
                    val intent = Intent(Settings_ACTIONS_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                    context.startActivity(intent)
                }
            ) {
                Text("Kecualikan GhOst daripada Doze Mode")
            }
        }
    }
}

private const val Settings_ACTIONS_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS =
    "android.settings.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS"
