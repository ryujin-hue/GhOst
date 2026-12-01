package dev.ghost.discord

import dev.ghost.discord.model.DiscordJson
import dev.ghost.discord.model.DiscordWebhookPayload
import java.io.IOException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Hasil percubaan penghantaran ke Discord.
 */
sealed interface SendOutcome {
    data object Success : SendOutcome

    /** Discord meminta tunggu (HTTP 429). */
    data class RetryAfter(val seconds: Long) : SendOutcome

    /** Ralat lain; [permanent] = true bermakna webhook perlu dibetulkan oleh pengguna. */
    data class Failure(
        val code: Int,
        val message: String,
        val permanent: Boolean
    ) : SendOutcome
}

/**
 * Penghantar webhook Discord.
 *
 * Handle HTTP 429 dengan membaca Retry-After (header atau badan JSON),
 * dan membezakan ralat sementara daripada ralat kekal (404/401/403).
 */
class DiscordSender(private val client: OkHttpClient) {

    fun send(webhookUrl: String, payload: DiscordWebhookPayload): SendOutcome {
        val json = DiscordJson.encodeToString(DiscordWebhookPayload.serializer(), payload)
        val request = Request.Builder()
            .url(webhookUrl)
            .post(json.toRequestBody("application/json".toMediaType()))
            .build()

        return try {
            client.newCall(request).execute().use { response ->
                when {
                    response.code == 204 || response.code == 200 -> SendOutcome.Success

                    response.code == 429 -> SendOutcome.RetryAfter(
                        retryAfterSeconds(response.header("Retry-After"), response.body?.string())
                    )

                    response.code == 404 -> SendOutcome.Failure(
                        response.code,
                        "Webhook tidak dijumpai (404) - URL mungkin telah dipadam",
                        permanent = true
                    )

                    response.code == 401 || response.code == 403 -> SendOutcome.Failure(
                        response.code,
                        "Webhook ditolak (${response.code})",
                        permanent = true
                    )

                    response.code >= 500 -> SendOutcome.Failure(
                        response.code,
                        "Ralat pelayan Discord (${response.code})",
                        permanent = false
                    )

                    else -> SendOutcome.Failure(
                        response.code,
                        "Ralat tidak dijangka (${response.code})",
                        permanent = false
                    )
                }
            }
        } catch (e: IOException) {
            SendOutcome.Failure(-1, e.message ?: "Ralat jaringan", permanent = false)
        }
    }

    private fun retryAfterSeconds(headerValue: String?, body: String?): Long {
        headerValue?.toLongOrNull()?.let { return it.coerceAtLeast(1L) }
        body?.let { raw ->
            runCatching {
                val element = Json.parseToJsonElement(raw).jsonObject["retry_after"]
                element?.jsonPrimitive?.doubleOrNull?.let { return it.toLong().coerceAtLeast(1L) }
            }
        }
        return 5L
    }
}
