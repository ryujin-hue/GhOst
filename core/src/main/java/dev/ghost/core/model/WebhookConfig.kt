package dev.ghost.core.model

/**
 * Konfigurasi webhook Discord.
 *
 * [encryptedUrl] menyimpan ciphertext AES/GCM (nilai base64) - URL asal tidak
 * pernah disimpan dalam bentuk teks biasa di dalam pangkalan data atau fail.
 */
data class WebhookConfig(
    val id: Long = 0,
    val label: String,
    val encryptedUrl: String,
    val urlHint: String? = null,
    val isEnabled: Boolean = true,
    val enabledEvents: Set<DiscordEventType> =
        DiscordEventType.entries.filter { it.defaultEnabled }.toSet(),
    val rateLimitPerMinute: Int = 30,
    val maxRetries: Int = 3,
    val lastSuccessAt: Long? = null,
    val lastErrorAt: Long? = null,
    val lastErrorMessage: String? = null
) {
    fun isEventEnabled(type: DiscordEventType): Boolean = isEnabled && type in enabledEvents
}
