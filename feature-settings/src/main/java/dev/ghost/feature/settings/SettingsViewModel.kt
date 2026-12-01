package dev.ghost.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.ghost.core.datastore.SettingsRepository
import dev.ghost.core.datastore.ThemeMode
import dev.ghost.core.model.LiveViewQuality
import dev.ghost.core.security.AppLockManager
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val appLockManager: AppLockManager
) : ViewModel() {

    val settings: StateFlow<dev.ghost.core.datastore.AppSettings> = settingsRepository.settings
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            dev.ghost.core.datastore.AppSettings()
        )

    fun setTheme(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.setTheme(mode) }
    }

    fun setLiveViewQuality(quality: LiveViewQuality) {
        viewModelScope.launch { settingsRepository.setLiveViewQuality(quality) }
    }

    fun setNotificationPrivacyMode(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setNotificationPrivacyMode(enabled) }
    }

    fun setPauseLiveViewInBackground(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setPauseLiveViewInBackground(enabled) }
    }

    fun hasPin(): Boolean = appLockManager.hasPin()

    fun setPin(pin: String): Boolean = runCatching {
        appLockManager.setPin(pin)
        true
    }.getOrDefault(false)
}
