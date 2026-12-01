package dev.ghost.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import dev.ghost.core.model.DiscordEventType

/**
 * Konfigurasi webhook Discord. URL disimpan sebagai ciphertext.
 */
@Entity(tableName = "webhook_configs")
data class WebhookConfigEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val label: String,
    val encryptedUrl: String,
    val urlHint: String?,
    val isEnabled: Boolean,
    val enabledEvents: Set<DiscordEventType>,
    val rateLimitPerMinute: Int,
    val maxRetries: Int,
    val lastSuccessAt: Long?,
    val lastErrorAt: Long?,
    val lastErrorMessage: String?
)
