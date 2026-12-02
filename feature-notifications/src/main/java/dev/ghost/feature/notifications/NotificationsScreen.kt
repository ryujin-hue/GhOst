package dev.ghost.feature.notifications

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.ghost.core.model.DiscordEventType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(viewModel: NotificationsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = { TopAppBar(title = { Text("Discord notifications") }) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(state.webhooks, key = { it.id }) { webhook ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(webhook.label, style = MaterialTheme.typography.titleSmall)
                        Text(
                            webhook.urlHint.orEmpty(),
                            style = MaterialTheme.typography.bodySmall
                        )

                        DiscordEventType.entries.forEach { type ->
                            FilterChip(
                                selected = type in webhook.enabledEvents,
                                onClick = {
                                    viewModel.toggleEvent(
                                        webhook.id,
                                        type,
                                        type !in webhook.enabledEvents
                                    )
                                },
                                label = { Text(type.eventName) }
                            )
                        }

                        OutlinedButton(onClick = { viewModel.testWebhook(webhook.id) }) {
                            Text("Test Webhook")
                        }
                    }
                }
            }
        }
    }
}
