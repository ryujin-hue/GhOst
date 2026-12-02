package dev.ghost.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.ghost.core.datastore.AppSettings
import dev.ghost.core.datastore.SettingsRepository
import dev.ghost.core.security.AppLockManager
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

data class LockState(
    val locked: Boolean = false,
    val hasPin: Boolean = false,
    val error: String? = null
)

/**
 * Holds process-wide UI state: the selected theme and whether the app lock is
 * currently engaged.
 *
 * The lock is engaged on launch and every time the app leaves the foreground,
 * then released only by a successful biometric or PIN check.
 */
@HiltViewModel
class RootViewModel @Inject constructor(
    settingsRepository: SettingsRepository,
    private val appLockManager: AppLockManager
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    private val _lockState = MutableStateFlow(
        LockState(locked = appLockManager.hasPin(), hasPin = appLockManager.hasPin())
    )
    val lockState: StateFlow<LockState> = _lockState

    fun onAppBackgrounded() {
        if (appLockManager.hasPin()) {
            _lockState.value = LockState(locked = true, hasPin = true)
        }
    }

    fun unlockWithPin(pin: String): Boolean {
        val valid = appLockManager.verifyPin(pin)
        _lockState.value = if (valid) {
            LockState(locked = false, hasPin = true)
        } else {
            LockState(locked = true, hasPin = true, error = "Incorrect PIN.")
        }
        return valid
    }

    fun onBiometricSuccess() {
        _lockState.value = LockState(locked = false, hasPin = true)
    }

    /** Re-reads the PIN state, for example after returning from Settings. */
    fun refreshLockRequirement() {
        val hasPin = appLockManager.hasPin()
        _lockState.value = _lockState.value.copy(hasPin = hasPin, locked = hasPin)
    }
}
