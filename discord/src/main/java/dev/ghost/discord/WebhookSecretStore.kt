package dev.ghost.discord

import dev.ghost.core.security.SecretCipher
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Menyimpan URL webhook dalam bentuk terenkripsi.
 *
 * URL asal hanya wujud dalam ingatan semasa penghantaran; bentuk yang
 * disimpan di pangkalan data ialah ciphertext AES/GCM.
 */
@Singleton
class WebhookSecretStore @Inject constructor(
    private val cipher: SecretCipher
) {

    fun encrypt(url: String): String = cipher.encrypt(url.trim())

    fun decrypt(payload: String): String = cipher.decrypt(payload)

    /**
     * Petunjuk URL yang selamat untuk dipaparkan (tidak mendedahkan rahsia).
     */
    fun mask(url: String): String {
        val fallback = "https://discord.com/api/webhooks/..."
        val uri = try {
            java.net.URI(url.trim())
        } catch (e: Exception) {
            return fallback
        }
        val id = uri.path?.substringAfterLast('/')?.takeIf { it.isNotEmpty() } ?: return fallback
        return "https://discord.com/api/webhooks/.../${id.takeLast(6)}"
    }

    fun isValidWebhookUrl(url: String): Boolean {
        val uri = try {
            java.net.URI(url.trim())
        } catch (e: Exception) {
            return false
        }
        val allowedHosts = setOf(
            "discord.com",
            "discordapp.com",
            "canary.discord.com",
            "ptb.discord.com"
        )
        return uri.scheme == "https" &&
            uri.host in allowedHosts &&
            (uri.path ?: "").startsWith("/api/webhooks/")
    }
}
