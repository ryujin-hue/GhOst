package dev.ghost.feature.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
                        Icon(Icons.Filled.PlayArrow, contentDescription = "Aplikasi")
                    }
                    IconButton(onClick = onOpenNotifications) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Notifikasi")
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Filled.Stop, contentDescription = "Tetapan")
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AssistChip(
                    onClick = viewModel::startAll,
                    label = { Text("Start semua (${state.runningCount})") }
                )
                AssistChip(
                    onClick = viewModel::stopAll,
                    label = { Text("Stop semua") }
                )
                if (state.crashedCount > 0) {
                    AssistChip(
                        onClick = {},
                        label = { Text("Crash: ${state.crashedCount}") }
                    )
                }
            }

            if (state.instances.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        "Belum ada instance",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        "Clone aplikasi daripada tab Aplikasi untuk bermula.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(state.instances, key = { it.id }) { instance ->
                        InstanceCard(
                            instance = instance,
                            onStart = { viewModel.start(instance) },
                            onStop = { viewModel.stop(instance) }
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
    onStop: () -> Unit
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
                    Text(
                        instance.packageName,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                StatusChip(instance.status)
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (instance.status.isActive) {
                    IconButton(onClick = onStop) {
                        Icon(Icons.Filled.Stop, contentDescription = "Hentikan")
                    }
                } else {
                    IconButton(onClick = onStart) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = "Mula")
                    }
                }
                FilterChip(
                    selected = instance.pinned,
                    onClick = {},
                    label = { Text("Pinned") }
                )
            }
        }
    }
}

@Composable
private fun StatusChip(status: InstanceStatus) {
    val color = when (status) {
        InstanceStatus.RUNNING -> Color(0xFF2ECC71)
        InstanceStatus.CRASHED -> Color(0xFFE74C3C)
        InstanceStatus.STARTING, InstanceStatus.STOPPING -> Color(0xFFF1C40F)
        InstanceStatus.STOPPED -> Color(0xFF95A5A6)
        InstanceStatus.SUSPENDED -> Color(0xFF9B59B6)
    }
    AssistChip(
        onClick = {},
        label = { Text(status.name, color = color) }
    )
}
