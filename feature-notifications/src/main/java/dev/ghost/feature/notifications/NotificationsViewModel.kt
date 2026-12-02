package dev.ghost.feature.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.ghost.core.database.dao.WebhookConfigDao
import dev.ghost.core.database.mapper.toDomain
import dev.ghost.core.model.DiscordEventType
import dev.ghost.core.model.WebhookConfig
import dev.ghost.discord.DiscordEventFactory
import dev.ghost.discord.DiscordSender
import dev.ghost.discord.SendOutcome
import dev.ghost.discord.WebhookSecretStore
import dev.ghost.core.util.TimeProvider
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class WebhookUiState(
    val webhooks: List<WebhookConfig> = emptyList(),
    val lastTestResult: String? = null
)

@HiltViewModel
class NotificationsViewModel @Inject constructor(
    private val webhookDao: WebhookConfigDao,
    private val secretStore: WebhookSecretStore,
    private val sender: DiscordSender,
    private val eventFactory: DiscordEventFactory,
    private val timeProvider: TimeProvider
) : ViewModel() {

    val uiState: StateFlow<WebhookUiState> = webhookDao.observeAll()
        .map { entities ->
            WebhookUiState(webhooks = entities.map { it.toDomain() })
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WebhookUiState())

    fun addWebhook(label: String, url: String): Boolean {
        if (!secretStore.isValidWebhookUrl(url)) return false
        viewModelScope.launch {
            webhookDao.upsert(
                dev.ghost.core.database.entity.WebhookConfigEntity(
                    label = label,
                    encryptedUrl = secretStore.encrypt(url),
                    urlHint = secretStore.mask(url),
                    isEnabled = true,
                    enabledEvents = DiscordEventType.entries
                        .filter { it.defaultEnabled }
                        .toSet(),
                    rateLimitPerMinute = 30,
                    maxRetries = 3,
                    lastSuccessAt = null,
                    lastErrorAt = null,
                    lastErrorMessage = null
                )
            )
        }
        return true
    }

    fun toggleEvent(webhookId: Long, type: DiscordEventType, enabled: Boolean) {
        viewModelScope.launch {
            val entity = webhookDao.getById(webhookId) ?: return@launch
            val updated = entity.enabledEvents.toMutableSet()
            if (enabled) updated += type else updated -= type
            webhookDao.update(entity.copy(enabledEvents = updated))
        }
    }

    fun testWebhook(webhookId: Long) {
        viewModelScope.launch {
            val entity = webhookDao.getById(webhookId) ?: return@launch
            val url = runCatching { secretStore.decrypt(entity.encryptedUrl) }.getOrNull()
            if (url.isNullOrBlank()) return@launch
            val payload = eventFactory.payload(
                type = DiscordEventType.INSTANCE_STARTED,
                appLabel = "Test",
                description = "GhOst webhook test - ${timeProvider.nowMillis()}"
            )
            val outcome = sender.send(url, payload)
            val message = when (outcome) {
                is SendOutcome.Success -> "Delivered successfully"
                is SendOutcome.RetryAfter -> "Rate limited (retry in ${outcome.seconds}s)"
                is SendOutcome.Failure -> "Failed: ${outcome.message}"
            }
            webhookDao.markError(webhookId, timeProvider.nowMillis(), message)
        }
    }
}
