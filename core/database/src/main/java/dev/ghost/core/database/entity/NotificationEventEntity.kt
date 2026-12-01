package dev.ghost.core.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import dev.ghost.core.model.DiscordEventType
import dev.ghost.core.model.NotificationDeliveryStatus

/**
 * Barisan notifikasi Discord. Rekod kekal sehingga berjaya dihantar
 * (atauzenia had percubaan) supaya tiada event hilang.
 */
@Entity(
    tableName = "notification_events",
    indices = [
        Index(value = ["status"]),
        Index(value = ["nextAttemptAt"]),
        Index(value = ["createdAt"])
    ]
)
data class NotificationEventEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val eventType: DiscordEventType,
    val instanceId: Long?,
    val webhookId: Long?,
    val appLabel: String,
    val title: String,
    val description: String,
    val color: Int,
    val payloadJson: String,
    val status: NotificationDeliveryStatus,
    val attempts: Int,
    val nextAttemptAt: Long,
    val createdAt: Long,
    val sentAt: Long?,
    val lastError: String?
)
