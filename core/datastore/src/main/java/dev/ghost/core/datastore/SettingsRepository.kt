package dev.ghost.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.ghost.core.model.LiveViewResolution
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class AppSettings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val liveViewResolution: LiveViewResolution = LiveViewResolution.HD_720,
    val liveViewFps: Int = 30,
    val autoRestart: Boolean = true,
    val notificationPrivacyMode: Boolean = true,
    val pauseLiveViewInBackground: Boolean = true,
    val maxConcurrentInstances: Int = 4
)

/**
 * Single source of truth for application settings (not instance data).
 *
 * Every value is persisted in DataStore and exposed as a single [AppSettings]
 * flow so the UI, Live View and Discord layers always read the same state.
 */
@Singleton
class SettingsRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {

    private object Keys {
        val THEME = stringPreferencesKey("theme")
        val LIVE_VIEW_RESOLUTION = stringPreferencesKey("live_view_resolution")
        val LIVE_VIEW_FPS = intPreferencesKey("live_view_fps")
        val AUTO_RESTART = booleanPreferencesKey("auto_restart")
        val NOTIFICATION_PRIVACY = booleanPreferencesKey("notification_privacy")
        val PAUSE_IN_BACKGROUND = booleanPreferencesKey("pause_live_view_background")
        val MAX_INSTANCES = intPreferencesKey("max_concurrent_instances")
    }

    val settings: Flow<AppSettings> = dataStore.data.map { prefs ->
        AppSettings(
            theme = prefs[Keys.THEME]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.SYSTEM,
            liveViewResolution = prefs[Keys.LIVE_VIEW_RESOLUTION]
                ?.let { runCatching { LiveViewResolution.valueOf(it) }.getOrNull() }
                ?: LiveViewResolution.HD_720,
            liveViewFps = (prefs[Keys.LIVE_VIEW_FPS] ?: 30).coerceIn(1, 60),
            autoRestart = prefs[Keys.AUTO_RESTART] ?: true,
            notificationPrivacyMode = prefs[Keys.NOTIFICATION_PRIVACY] ?: true,
            pauseLiveViewInBackground = prefs[Keys.PAUSE_IN_BACKGROUND] ?: true,
            maxConcurrentInstances = (prefs[Keys.MAX_INSTANCES] ?: 4).coerceIn(1, 16)
        )
    }

    suspend fun setTheme(mode: ThemeMode) {
        dataStore.edit { it[Keys.THEME] = mode.name }
    }

    suspend fun setLiveViewResolution(resolution: LiveViewResolution) {
        dataStore.edit { it[Keys.LIVE_VIEW_RESOLUTION] = resolution.name }
    }

    suspend fun setLiveViewFps(fps: Int) {
        dataStore.edit { it[Keys.LIVE_VIEW_FPS] = fps.coerceIn(1, 60) }
    }

    suspend fun setAutoRestart(enabled: Boolean) {
        dataStore.edit { it[Keys.AUTO_RESTART] = enabled }
    }

    suspend fun setNotificationPrivacyMode(enabled: Boolean) {
        dataStore.edit { it[Keys.NOTIFICATION_PRIVACY] = enabled }
    }

    suspend fun setPauseLiveViewInBackground(enabled: Boolean) {
        dataStore.edit { it[Keys.PAUSE_IN_BACKGROUND] = enabled }
    }

    suspend fun setMaxConcurrentInstances(value: Int) {
        dataStore.edit { it[Keys.MAX_INSTANCES] = value.coerceIn(1, 16) }
    }
}
