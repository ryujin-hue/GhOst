package dev.ghost.feature.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.ghost.core.model.Instance
import dev.ghost.core.model.InstanceStatus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    onOpenInstances: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenNotifications: () -> Unit,
    viewModel: DashboardViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("GhOst") },
                actions = {
                    IconButton(onClick = onOpenInstances) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = "Apps")
                    }
                    IconButton(onClick = onOpenNotifications) {
                        Icon(Icons.Filled.Notifications, contentDescription = "Notifications")
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = "Settings")
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AssistChip(
                    onClick = viewModel::startAll,
                    label = { Text("Start all (${state.runningCount})") }
                )
                AssistChip(
                    onClick = viewModel::stopAll,
                    label = { Text("Stop all") }
                )
                if (state.crashedCount > 0) {
                    StatusBadge(
                        label = "Crashed: ${state.crashedCount}",
                        color = Color(0xFFE74C3C)
                    )
                }
            }

            if (state.instances.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text("No instances yet", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Clone an app from the Apps tab to get started.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(state.instances, key = { it.id }) { instance ->
                        InstanceCard(
                            instance = instance,
                            onStart = { viewModel.start(instance) },
                            onStop = { viewModel.stop(instance) },
                            onTogglePin = { viewModel.togglePinned(instance) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InstanceCard(
    instance: Instance,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onTogglePin: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(instance.displayName, style = MaterialTheme.typography.titleMedium)
                    Text(instance.packageName, style = MaterialTheme.typography.bodySmall)
                }
                StatusBadge(label = instance.status.name, color = instance.status.color)
            }

            if (instance.status == InstanceStatus.RUNNING) {
                LivePreviewCard(
                    instanceId = instance.id,
                    modifier = Modifier.padding(top = 12.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (instance.status.isActive) {
                    IconButton(onClick = onStop) {
                        Icon(Icons.Filled.Stop, contentDescription = "Stop")
                    }
                } else {
                    IconButton(onClick = onStart) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = "Start")
                    }
                }
                IconButton(onClick = onTogglePin) {
                    Icon(
                        imageVector = if (instance.pinned) Icons.Filled.Star else Icons.Filled.StarBorder,
                        contentDescription = if (instance.pinned) "Unpin" else "Pin"
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusBadge(label: String, color: Color) {
    Surface(
        color = color.copy(alpha = 0.16f),
        shape = RoundedCornerShape(50)
    ) {
        Text(
            text = label,
            color = color,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

private val InstanceStatus.color: Color
    get() = when (this) {
        InstanceStatus.RUNNING -> Color(0xFF2ECC71)
        InstanceStatus.CRASHED -> Color(0xFFE74C3C)
        InstanceStatus.STARTING, InstanceStatus.STOPPING -> Color(0xFFF1C40F)
        InstanceStatus.STOPPED -> Color(0xFF95A5A6)
        InstanceStatus.SUSPENDED -> Color(0xFF9B59B6)
    }
