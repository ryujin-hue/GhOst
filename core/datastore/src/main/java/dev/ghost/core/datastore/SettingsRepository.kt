package dev.ghost.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.ghost.core.model.LiveViewQuality
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class AppSettings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val liveViewQuality: LiveViewQuality = LiveViewQuality.MEDIUM,
    val autoRestart: Boolean = true,
    val notificationPrivacyMode: Boolean = true,
    val pauseLiveViewInBackground: Boolean = true,
    val maxConcurrentInstances: Int = 4
)

/**
 * Sumber kebenaran untuk tetapan aplikasi (bukan data instance).
 */
@Singleton
class SettingsRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {

    private object Keys {
        val THEME = stringPreferencesKey("theme")
        val LIVE_VIEW_QUALITY = stringPreferencesKey("live_view_quality")
        val AUTO_RESTART = booleanPreferencesKey("auto_restart")
        val NOTIFICATION_PRIVACY = booleanPreferencesKey("notification_privacy")
        val PAUSE_IN_BACKGROUND = booleanPreferencesKey("pause_live_view_background")
        val MAX_INSTANCES = intPreferencesKey("max_concurrent_instances")
    }

    val settings: Flow<AppSettings> = dataStore.data.map { prefs ->
        AppSettings(
            theme = prefs[Keys.THEME]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.SYSTEM,
            liveViewQuality = prefs[Keys.LIVE_VIEW_QUALITY]
                ?.let { runCatching { LiveViewQuality.valueOf(it) }.getOrNull() }
                ?: LiveViewQuality.MEDIUM,
            autoRestart = prefs[Keys.AUTO_RESTART] ?: true,
            notificationPrivacyMode = prefs[Keys.NOTIFICATION_PRIVACY] ?: true,
            pauseLiveViewInBackground = prefs[Keys.PAUSE_IN_BACKGROUND] ?: true,
            maxConcurrentInstances = prefs[Keys.MAX_INSTANCES] ?: 4
        )
    }

    suspend fun setTheme(mode: ThemeMode) {
        dataStore.edit { it[Keys.THEME] = mode.name }
    }

    suspend fun setLiveViewQuality(quality: LiveViewQuality) {
        dataStore.edit { it[Keys.LIVE_VIEW_QUALITY] = quality.name }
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
