package dev.ghost.discord

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dev.ghost.core.database.dao.NotificationEventDao
import dev.ghost.core.database.dao.WebhookConfigDao
import dev.ghost.core.model.NotificationDeliveryStatus
import dev.ghost.core.util.TimeProvider
import dev.ghost.discord.model.DiscordJson
import dev.ghost.discord.model.DiscordWebhookPayload

/**
 * Worker that drains the durable Discord notification queue.
 *
 * Handles HTTP 429 (rate limit), exponential backoff and permanent failures.
 */
@HiltWorker
class DiscordDeliveryWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val eventDao: NotificationEventDao,
    private val webhookDao: WebhookConfigDao,
    private val sender: DiscordSender,
    private val rateLimiter: DiscordRateLimiter,
    private val secretStore: WebhookSecretStore,
    private val timeProvider: TimeProvider
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val now = timeProvider.nowMillis()
        val pending = eventDao.claimPending(
            status = NotificationDeliveryStatus.PENDING,
            now = now,
            limit = 20
        )

        if (pending.isEmpty()) return Result.success()

        var retryLater = false

        for (event in pending) {
            val webhookId = event.webhookId
            if (webhookId == null) {
                eventDao.markFailed(event.id, NotificationDeliveryStatus.FAILED, "No webhook configured")
                continue
            }

            val webhook = webhookDao.getById(webhookId)
            if (webhook == null || !webhook.isEnabled) {
                eventDao.markFailed(
                    event.id,
                    NotificationDeliveryStatus.SKIPPED,
                    "Webhook is disabled or was deleted"
                )
                continue
            }

            if (!rateLimiter.tryAcquire(webhookId, webhook.rateLimitPerMinute)) {
                val wait = rateLimiter.millisUntilAvailable(webhookId, webhook.rateLimitPerMinute)
                eventDao.markRetry(event.id, "Rate limited", timeProvider.nowMillis() + wait)
                retryLater = true
                continue
            }

            val url = runCatching { secretStore.decrypt(webhook.encryptedUrl) }.getOrNull()
            if (url.isNullOrBlank()) {
                eventDao.markFailed(
                    event.id,
                    NotificationDeliveryStatus.FAILED,
                    "Unable to decrypt the webhook URL"
                )
                continue
            }

            val payload = runCatching {
                DiscordJson.decodeFromString(DiscordWebhookPayload.serializer(), event.payloadJson)
            }.getOrNull()

            if (payload == null) {
                eventDao.markFailed(event.id, NotificationDeliveryStatus.FAILED, "Corrupt notification payload")
                continue
            }

            when (val outcome = sender.send(url, payload)) {
                is SendOutcome.Success -> {
                    eventDao.markSent(
                        event.id,
                        NotificationDeliveryStatus.SENT,
                        timeProvider.nowMillis()
                    )
                    webhookDao.markSuccess(webhookId, timeProvider.nowMillis())
                }

                is SendOutcome.RetryAfter -> {
                    eventDao.markRetry(
                        event.id,
                        "HTTP 429, retry in ${outcome.seconds}s",
                        timeProvider.nowMillis() + outcome.seconds * 1000L
                    )
                    retryLater = true
                }

                is SendOutcome.Failure -> {
                    if (outcome.permanent) {
                        eventDao.markFailed(event.id, NotificationDeliveryStatus.FAILED, outcome.message)
                        webhookDao.markError(
                            webhookId,
                            timeProvider.nowMillis(),
                            outcome.message
                        )
                    } else {
                        val backoff = backoffMillis(event.attempts)
                        eventDao.markRetry(
                            event.id,
                            outcome.message,
                            timeProvider.nowMillis() + backoff
                        )
                        retryLater = true
                    }
                }
            }
        }

        return if (retryLater) Result.retry() else Result.success()
    }

    private fun backoffMillis(attempts: Int): Long {
        val exponent = attempts.coerceIn(0, 5)
        return (30_000L * (1L shl exponent)).coerceAtMost(30 * 60_000L)
    }
}
