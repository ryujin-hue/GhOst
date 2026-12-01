package dev.ghost.discord

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import dev.ghost.core.database.dao.NotificationEventDao
import dev.ghost.core.database.dao.WebhookConfigDao
import dev.ghost.core.database.entity.NotificationEventEntity
import dev.ghost.core.model.DiscordEventType
import dev.ghost.core.model.Instance
import dev.ghost.core.model.NotificationDeliveryStatus
import dev.ghost.core.util.TimeProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.ghost.discord.model.DiscordJson
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Menukar event domain menjadi notifikasi Discord.
 *
 * Aliran: event -> semak webhook yang diaktifkan -> simpan ke pangkalan data
 * (barisan tahan lasak) -> jadualkan worker penghantaran.
 */
@Singleton
class DiscordNotificationDispatcher @Inject constructor(
    @ApplicationContext private val context: Context,
    private val eventDao: NotificationEventDao,
    private val webhookDao: WebhookConfigDao,
    private val eventFactory: DiscordEventFactory,
    private val timeProvider: TimeProvider
) {

    companion object {
        const val WORK_NAME = "ghost-discord-dispatch"
    }

    /**
     * Returns bilangan notifikasi yang berjaya dijadualkan.
     */
    suspend fun notify(
        type: DiscordEventType,
        instance: Instance?,
        appLabel: String,
        extraFields: Map<String, String> = emptyMap()
    ): Int {
        val webhooks = webhookDao.getEnabled()
            .filter { it.isEnabled && type in it.enabledEvents }
        if (webhooks.isEmpty()) return 0

        val now = timeProvider.nowMillis()
        val payload = instance?.let {
            eventFactory.payloadForInstance(type, it, extraFields, isoTimestamp(now))
        } ?: eventFactory.payload(
            type = type,
            appLabel = appLabel,
            description = extraFields["description"] ?: "Event ${type.eventName}",
            extraFields = extraFields - "description",
            timestampIso = isoTimestamp(now)
        )

        val payloadJson = DiscordJson.encodeToString(
            dev.ghost.discord.model.DiscordWebhookPayload.serializer(),
            payload
        )

        var queued = 0
        webhooks.forEach { webhook ->
            eventDao.insert(
                NotificationEventEntity(
                    eventType = type,
                    instanceId = instance?.id,
                    webhookId = webhook.id,
                    appLabel = appLabel,
                    title = payload.embeds.firstOrNull()?.title ?: type.eventName,
                    description = payload.embeds.firstOrNull()?.description.orEmpty(),
                    color = type.color,
                    payloadJson = payloadJson,
                    status = NotificationDeliveryStatus.PENDING,
                    attempts = 0,
                    nextAttemptAt = now,
                    createdAt = now,
                    sentAt = null,
                    lastError = null
                )
            )
            queued++
        }

        enqueueWorker()
        return queued
    }

    /**
     * Kemas kini status sehingga event sentiasa boleh dievaluasi semula.
     */
    suspend fun retryFailedEvent(eventId: Long) {
        val event = eventDao.getById(eventId) ?: return
        eventDao.update(
            event.copy(
                status = NotificationDeliveryStatus.PENDING,
                nextAttemptAt = timeProvider.nowMillis()
            )
        )
        enqueueWorker()
    }

    fun enqueueWorker() {
        val request = OneTimeWorkRequestBuilder<DiscordDeliveryWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            WORK_NAME,
            ExistingWorkPolicy.APPEND_OR_REPLACE,
            request
        )
    }

    private fun isoTimestamp(millis: Long): String =
        java.time.Instant.ofEpochMilli(millis).toString()
}
