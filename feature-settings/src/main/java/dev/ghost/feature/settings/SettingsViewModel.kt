package dev.ghost.feature.settings

import android.content.Context
import android.os.Build
import android.os.PowerManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.ghost.core.database.dao.WebhookConfigDao
import dev.ghost.core.database.entity.WebhookConfigEntity
import dev.ghost.core.database.mapper.toDomain
import dev.ghost.core.datastore.AppSettings
import dev.ghost.core.datastore.SettingsRepository
import dev.ghost.core.datastore.ThemeMode
import dev.ghost.core.model.DiscordEventType
import dev.ghost.core.model.LiveViewResolution
import dev.ghost.core.model.WebhookConfig
import dev.ghost.core.security.AppLockManager
import dev.ghost.core.util.TimeProvider
import dev.ghost.discord.DiscordEventFactory
import dev.ghost.discord.DiscordSender
import dev.ghost.discord.SendOutcome
import dev.ghost.discord.WebhookSecretStore
import dev.ghost.engine.VirtualEngine
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val webhook: WebhookConfig? = null,
    val hasPin: Boolean = false,
    val batteryOptimizationIgnored: Boolean = false,
    val cacheBytes: Long = 0L,
    val engineName: String = "",
    val engineReady: Boolean = false
)

data class WebhookUiState(
    val urlInput: String = "",
    val revealed: Boolean = false,
    val busy: Boolean = false,
    val message: String? = null,
    val messageIsError: Boolean = false
)

/**
 * Backs the Settings screen. Every control writes persisted state and every
 * network or system action reports its real result to the UI.
 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val webhookDao: WebhookConfigDao,
    private val secretStore: WebhookSecretStore,
    private val sender: DiscordSender,
    private val eventFactory: DiscordEventFactory,
    private val appLockManager: AppLockManager,
    private val engine: VirtualEngine,
    private val timeProvider: TimeProvider,
    @ApplicationContext private val context: Context
) : ViewModel() {

    companion object {
        /** Single webhook row owned by the Settings screen. */
        const val WEBHOOK_LABEL = "Discord"

        const val INVALID_URL_MESSAGE =
            "Invalid webhook URL. It must be an https://discord.com/api/webhooks/… URL."
    }

    private val busy = MutableStateFlow(false)
    private val webhookMessage = MutableStateFlow<Pair<String?, Boolean>>(null to false)
    private val webhookUrlInput = MutableStateFlow("")
    private val revealed = MutableStateFlow(false)
    private val cacheBytes = MutableStateFlow(0L)

    /** Bumped whenever a locally-read system value (PIN, battery, cache) changes. */
    private val localRefresh = MutableStateFlow(0)

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsRepository.settings,
        webhookDao.observeAll(),
        cacheBytes,
        localRefresh
    ) { settings, webhooks, cache, _ ->
        SettingsUiState(
            settings = settings,
            webhook = webhooks.firstOrNull()?.toDomain(),
            hasPin = appLockManager.hasPin(),
            batteryOptimizationIgnored = isIgnoringBatteryOptimizations(),
            cacheBytes = cache,
            engineName = engine.name,
            engineReady = engine.capabilities.supportsCloning
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState()
    )

    val webhookUiState: StateFlow<WebhookUiState> = combine(
        webhookUrlInput,
        revealed,
        busy,
        webhookMessage
    ) { input, reveal, isBusy, message ->
        WebhookUiState(
            urlInput = input,
            revealed = reveal,
            busy = isBusy,
            message = message.first,
            messageIsError = message.second
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = WebhookUiState()
    )

    init {
        refreshBatteryState()
    }

    // ---------------------------------------------------------------- settings

    fun setTheme(mode: ThemeMode) = launchPersist { settingsRepository.setTheme(mode) }

    fun setLiveViewResolution(resolution: LiveViewResolution) =
        launchPersist { settingsRepository.setLiveViewResolution(resolution) }

    fun setLiveViewFps(fps: Int) = launchPersist { settingsRepository.setLiveViewFps(fps) }

    fun setAutoRestart(enabled: Boolean) =
        launchPersist { settingsRepository.setAutoRestart(enabled) }

    fun setNotificationPrivacyMode(enabled: Boolean) =
        launchPersist { settingsRepository.setNotificationPrivacyMode(enabled) }

    fun setPauseLiveViewInBackground(enabled: Boolean) =
        launchPersist { settingsRepository.setPauseLiveViewInBackground(enabled) }

    fun setMaxConcurrentInstances(value: Int) =
        launchPersist { settingsRepository.setMaxConcurrentInstances(value) }

    private fun launchPersist(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }

    // ----------------------------------------------------------------- webhook

    fun onWebhookUrlChanged(value: String) {
        webhookUrlInput.value = value
        webhookMessage.value = null to false
    }

    fun toggleWebhookVisibility() {
        val next = !revealed.value
        revealed.value = next
        if (next && webhookUrlInput.value.isBlank()) {
            val stored = uiState.value.webhook ?: return
            webhookUrlInput.value = runCatching {
                secretStore.decrypt(stored.encryptedUrl)
            }.getOrElse {
                webhookMessage.value = "Stored webhook could not be decrypted." to true
                ""
            }
        }
    }

    fun saveWebhook() {
        val url = webhookUrlInput.value.trim()
        if (!secretStore.isValidWebhookUrl(url)) {
            webhookMessage.value = (INVALID_URL_MESSAGE to true)
            return
        }
        viewModelScope.launch {
            busy.value = true
            runCatching {
                val existing = webhookDao.observeAllOnce()
                webhookDao.upsert(
                    WebhookConfigEntity(
                        id = existing?.id ?: 0L,
                        label = existing?.label ?: WEBHOOK_LABEL,
                        encryptedUrl = secretStore.encrypt(url),
                        urlHint = secretStore.mask(url),
                        isEnabled = true,
                        enabledEvents = existing?.enabledEvents
                            ?: DiscordEventType.entries
                                .filter { it.defaultEnabled }
                                .toSet(),
                        rateLimitPerMinute = existing?.rateLimitPerMinute ?: 30,
                        maxRetries = existing?.maxRetries ?: 3,
                        lastSuccessAt = existing?.lastSuccessAt,
                        lastErrorAt = existing?.lastErrorAt,
                        lastErrorMessage = existing?.lastErrorMessage
                    )
                )
            }.onSuccess {
                webhookMessage.value = "Webhook saved and encrypted with the Android Keystore." to false
                webhookUrlInput.value = url
            }.onFailure { error ->
                webhookMessage.value = ("Could not save the webhook: ${error.message}" to true)
            }
            busy.value = false
        }
    }

    fun clearWebhook() {
        viewModelScope.launch {
            val existing = webhookDao.observeAllOnce() ?: return@launch
            webhookDao.delete(existing)
            webhookUrlInput.value = ""
            revealed.value = false
            webhookMessage.value = "Webhook removed." to false
        }
    }

    /** Sends a real POST to the configured webhook and reports the HTTP result. */
    fun testWebhook() {
        viewModelScope.launch {
            busy.value = true
            webhookMessage.value = null to false
            val url = resolveWebhookUrl()
            if (url == null) {
                webhookMessage.value = ("No valid webhook URL is configured." to true)
                busy.value = false
                return@launch
            }
            val payload = eventFactory.payload(
                type = DiscordEventType.INSTANCE_STARTED,
                appLabel = "GhOst test",
                description = "Test notification sent from GhOst settings."
            )
            val result = withContext(Dispatchers.IO) { sender.send(url, payload) }
            webhookMessage.value = when (result) {
                is SendOutcome.Success -> "Test succeeded (HTTP 204)." to false
                is SendOutcome.RetryAfter ->
                    "Discord rate limited this webhook. Retry in ${result.seconds}s." to true
                is SendOutcome.Failure ->
                    "Test failed (HTTP ${result.code}): ${result.message}" to true
            }
            busy.value = false
        }
    }

    fun setEventEnabled(type: DiscordEventType, enabled: Boolean) {
        viewModelScope.launch {
            val existing = webhookDao.observeAllOnce()
            if (existing == null) {
                webhookMessage.value = ("Save a webhook URL before choosing events." to true)
                return@launch
            }
            val events = existing.enabledEvents.toMutableSet()
            if (enabled) events += type else events -= type
            webhookDao.update(existing.copy(enabledEvents = events))
        }
    }

    private suspend fun resolveWebhookUrl(): String? {
        val typed = webhookUrlInput.value.trim()
        if (typed.isNotEmpty()) {
            return typed.takeIf { secretStore.isValidWebhookUrl(it) }
        }
        val stored = webhookDao.observeAllOnce() ?: return null
        return runCatching { secretStore.decrypt(stored.encryptedUrl) }.getOrNull()
    }

    private suspend fun WebhookConfigDao.observeAllOnce(): WebhookConfigEntity? =
        observeAll().first().firstOrNull()

    // ---------------------------------------------------------------- app lock

    fun setPin(pin: String): Boolean {
        if (pin.length < 4) return false
        return runCatching {
            appLockManager.setPin(pin)
            localRefresh.value += 1
            true
        }.getOrDefault(false)
    }

    fun verifyPin(pin: String): Boolean = appLockManager.verifyPin(pin)

    fun clearPin() {
        appLockManager.clearPin()
        localRefresh.value += 1
    }

    fun hasPin(): Boolean = appLockManager.hasPin()

    // ----------------------------------------------------------------- battery

    /** Re-reads PIN, battery and cache state after returning from system UI. */
    fun refreshBatteryState() {
        localRefresh.value += 1
        refreshCacheSize()
    }

    private fun isIgnoringBatteryOptimizations(): Boolean {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            ?: return false
        return powerManager.isIgnoringBatteryOptimizations(context.packageName)
    }

    // ----------------------------------------------------------------- storage

    fun refreshCacheSize() {
        viewModelScope.launch {
            cacheBytes.value = withContext(Dispatchers.IO) { directorySize(context.cacheDir) }
        }
    }

    fun clearCache() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
            }
            refreshCacheSize()
        }
    }

    private fun directorySize(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    // ------------------------------------------------------------------- about

    val engineDescription: String
        get() {
            val capabilities = engine.capabilities
            return if (capabilities.supportsCloning) {
                "Engine \"${engine.name}\" is active (max ${capabilities.maxInstances} instances)."
            } else {
                "No virtualization engine is installed. Cloning and launching apps are disabled."
            }
        }

    val deviceSummary: String
        get() = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) · " +
            "${Build.SUPPORTED_ABIS.firstOrNull().orEmpty()}"
}
