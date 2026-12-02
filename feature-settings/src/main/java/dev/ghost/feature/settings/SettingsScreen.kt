package dev.ghost.feature.settings

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.ghost.core.datastore.ThemeMode
import dev.ghost.core.model.DiscordEventType
import dev.ghost.core.model.LIVE_VIEW_FPS_OPTIONS
import dev.ghost.core.model.LiveViewResolution

/**
 * Settings screen. All values are persisted through [SettingsViewModel] and
 * applied by the app (theme, app lock), the Live View layer (resolution, FPS,
 * background pause) and the Discord dispatcher (webhook, per-event toggles,
 * privacy mode).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    versionName: String = "unknown",
    versionCode: Int = 0,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val webhookState by viewModel.webhookUiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val settings = state.settings

    var showPinDialog by remember { mutableStateOf(false) }
    var showLicenses by remember { mutableStateOf(false) }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Settings") }) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                SettingsSection("Appearance") {
                    Text("Theme", style = MaterialTheme.typography.bodyMedium)
                    ChipRow {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.theme == mode,
                                onClick = { viewModel.setTheme(mode) },
                                label = { Text(mode.displayName) }
                            )
                        }
                    }
                }
            }

            item {
                SettingsSection("Live View") {
                    Text("Resolution", style = MaterialTheme.typography.bodyMedium)
                    ChipRow {
                        LiveViewResolution.entries.forEach { resolution ->
                            FilterChip(
                                selected = settings.liveViewResolution == resolution,
                                onClick = { viewModel.setLiveViewResolution(resolution) },
                                label = { Text(resolution.label) }
                            )
                        }
                    }
                    Text("Frame rate", style = MaterialTheme.typography.bodyMedium)
                    ChipRow {
                        LIVE_VIEW_FPS_OPTIONS.forEach { fps ->
                            FilterChip(
                                selected = settings.liveViewFps == fps,
                                onClick = { viewModel.setLiveViewFps(fps) },
                                label = { Text("$fps fps") }
                            )
                        }
                    }
                    SwitchRow(
                        title = "Pause rendering in background",
                        subtitle = "Stop the preview when the app is not visible.",
                        checked = settings.pauseLiveViewInBackground,
                        onCheckedChange = viewModel::setPauseLiveViewInBackground
                    )
                    SwitchRow(
                        title = "Auto-restart crashed instances",
                        subtitle = "Restart at most 3 times in 5 minutes.",
                        checked = settings.autoRestart,
                        onCheckedChange = viewModel::setAutoRestart
                    )
                }
            }

            item {
                SettingsSection("Discord notifications") {
                    OutlinedTextField(
                        value = webhookState.urlInput,
                        onValueChange = viewModel::onWebhookUrlChanged,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Webhook URL") },
                        singleLine = true,
                        visualTransformation = if (webhookState.revealed) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        supportingText = {
                            val hint = state.webhook?.urlHint
                            Text(
                                hint?.let { "Saved: $it" }
                                    ?: "No webhook saved yet."
                            )
                        }
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = viewModel::toggleWebhookVisibility) {
                            Text(if (webhookState.revealed) "Hide" else "Show")
                        }
                        Button(
                            onClick = viewModel::saveWebhook,
                            enabled = !webhookState.busy
                        ) { Text("Save") }
                        OutlinedButton(
                            onClick = viewModel::testWebhook,
                            enabled = !webhookState.busy
                        ) { Text(if (webhookState.busy) "Testing…" else "Test") }
                        TextButton(onClick = viewModel::clearWebhook) { Text("Remove") }
                    }

                    webhookState.message?.let { message ->
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (webhookState.messageIsError) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    Text("Events", style = MaterialTheme.typography.bodyMedium)
                    DiscordEventType.entries.forEach { type ->
                        SwitchRow(
                            title = type.title,
                            subtitle = null,
                            checked = state.webhook?.isEventEnabled(type) == true,
                            onCheckedChange = { enabled -> viewModel.setEventEnabled(type, enabled) }
                        )
                    }

                    SwitchRow(
                        title = "Notification privacy mode",
                        subtitle = "Hide app labels and instance ids from Discord messages.",
                        checked = settings.notificationPrivacyMode,
                        onCheckedChange = viewModel::setNotificationPrivacyMode
                    )
                }
            }

            item {
                SettingsSection("Security") {
                    SwitchRow(
                        title = "App lock",
                        subtitle = if (state.hasPin) {
                            "PIN is set. Unlock with biometrics or the PIN on launch."
                        } else {
                            "Require biometrics or a PIN when the app opens."
                        },
                        checked = state.hasPin,
                        onCheckedChange = { enabled ->
                            if (enabled) {
                                showPinDialog = true
                            } else {
                                viewModel.clearPin()
                            }
                        }
                    )
                }
            }

            item {
                SettingsSection("Performance") {
                    Text(
                        "Maximum concurrent instances: ${settings.maxConcurrentInstances}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Slider(
                        value = settings.maxConcurrentInstances.toFloat(),
                        onValueChange = { viewModel.setMaxConcurrentInstances(it.toInt()) },
                        valueRange = 1f..16f,
                        steps = 14
                    )
                }
            }

            item {
                SettingsSection("Battery") {
                    Text(
                        text = if (state.batteryOptimizationIgnored) {
                            "GhOst is exempt from battery optimization."
                        } else {
                            "Battery optimization may stop instances in the background."
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(
                                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                Uri.parse("package:${context.packageName}")
                            )
                            runCatching { context.startActivity(intent) }
                            viewModel.refreshBatteryState()
                        }
                    ) { Text("Request battery optimization exemption") }
                }
            }

            item {
                SettingsSection("Storage") {
                    Text(
                        "Cache size: ${formatBytes(state.cacheBytes)}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = viewModel::refreshCacheSize) {
                            Text("Refresh")
                        }
                        OutlinedButton(onClick = viewModel::clearCache) {
                            Text("Clear cache")
                        }
                    }
                }
            }

            item {
                SettingsSection("About") {
                    Text("GhOst $versionName (build $versionCode)")
                    Text(
                        "Engine: ${state.engineName}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        viewModel.engineDescription,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        viewModel.deviceSummary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedButton(onClick = { showLicenses = true }) {
                        Text("Open-source licenses")
                    }
                }
            }
        }
    }

    if (showPinDialog) {
        PinDialog(
            onDismiss = { showPinDialog = false },
            onConfirm = { pin ->
                val success = viewModel.setPin(pin)
                showPinDialog = false
                success
            }
        )
    }

    if (showLicenses) {
        LicensesDialog(onDismiss = { showLicenses = false })
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun ChipRow(content: @Composable () -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        content()
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            subtitle?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun PinDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Boolean
) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Set app lock PIN") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Choose a PIN with at least 4 digits.")
                OutlinedTextField(
                    value = pin,
                    onValueChange = {
                        pin = it.filter(Char::isDigit).take(8)
                        error = null
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    label = { Text("PIN") }
                )
                error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (pin.length < 4) {
                    error = "PIN must be at least 4 digits."
                } else if (!onConfirm(pin)) {
                    error = "Could not save the PIN."
                }
            }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun LicensesDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Open-source licenses") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LICENSES.forEach { (name, license) ->
                    Text("$name — $license", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

private val LICENSES = listOf(
    "AndroidX / Jetpack Compose" to "Apache-2.0",
    "Kotlin & kotlinx.coroutines" to "Apache-2.0",
    "Dagger Hilt" to "Apache-2.0",
    "OkHttp" to "Apache-2.0",
    "Room" to "Apache-2.0",
    "DataStore" to "Apache-2.0",
    "WorkManager" to "Apache-2.0",
    "GhOst" to "Apache-2.0"
)

private val ThemeMode.displayName: String
    get() = when (this) {
        ThemeMode.SYSTEM -> "System"
        ThemeMode.LIGHT -> "Light"
        ThemeMode.DARK -> "Dark"
    }

private val DiscordEventType.title: String
    get() = when (this) {
        DiscordEventType.INSTANCE_STARTED -> "Instance started"
        DiscordEventType.INSTANCE_STOPPED -> "Instance stopped"
        DiscordEventType.INSTANCE_CRASHED -> "Instance crashed"
        DiscordEventType.APP_CLONED -> "App cloned"
        DiscordEventType.LIVE_VIEW_STARTED -> "Live View started"
        DiscordEventType.LIVE_VIEW_STOPPED -> "Live View stopped"
        DiscordEventType.BACKUP_SUCCESS -> "Backup succeeded"
        DiscordEventType.BACKUP_FAILED -> "Backup failed"
        DiscordEventType.UPDATE_AVAILABLE -> "Update available"
    }

private fun formatBytes(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val units = arrayOf("KB", "MB", "GB")
    var value = bytes.toDouble()
    var unitIndex = -1
    while (value >= 1024 && unitIndex < units.lastIndex) {
        value /= 1024
        unitIndex++
    }
    return String.format(java.util.Locale.US, "%.1f %s", value, units[unitIndex])
}
