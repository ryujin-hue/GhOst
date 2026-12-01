package dev.ghost.core.model

/**
 * Jenis event yang boleh dihantar ke Discord.
 *
 * @param eventName nama stabil untuk storan & API.
 * @param color warna embed Discord (ARGB).
 * @param defaultEnabled sama ada diaktifkan secara lalai.
 */
enum class DiscordEventType(
    val eventName: String,
    val color: Int,
    val defaultEnabled: Boolean
) {
    INSTANCE_STARTED("INSTANCE_STARTED", 0x2ECC71, true),
    INSTANCE_STOPPED("INSTANCE_STOPPED", 0x95A5A6, true),
    INSTANCE_CRASHED("INSTANCE_CRASHED", 0xE74C3C, true),
    APP_CLONED("APP_CLONED", 0x9B59B6, true),
    LIVE_VIEW_STARTED("LIVE_VIEW_STARTED", 0x3498DB, false),
    LIVE_VIEW_STOPPED("LIVE_VIEW_STOPPED", 0x34495E, false),
    BACKUP_SUCCESS("BACKUP_SUCCESS", 0x27AE60, false),
    BACKUP_FAILED("BACKUP_FAILED", 0xC0392B, false),
    UPDATE_AVAILABLE("UPDATE_AVAILABLE", 0xF1C40F, false);

    companion object {
        fun fromEventName(name: String): DiscordEventType? =
            entries.firstOrNull { it.eventName.equals(name, ignoreCase = true) }
    }
}

/**
 * Status penghantaran satu notifikasi.
 */
enum class NotificationDeliveryStatus {
    PENDING,
    SENT,
    FAILED,
    SKIPPED
}

/**
 * Satu rekod event notifikasi (juga berfungsi sebagai barisan hantar semula).
 */
data class NotificationEvent(
    val id: Long = 0,
    val eventType: DiscordEventType,
    val instanceId: Long? = null,
    val webhookId: Long? = null,
    val appLabel: String,
    val title: String,
    val description: String,
    val color: Int,
    val payloadJson: String,
    val status: NotificationDeliveryStatus = NotificationDeliveryStatus.PENDING,
    val attempts: Int = 0,
    val nextAttemptAt: Long = 0L,
    val createdAt: Long,
    val sentAt: Long? = null,
    val lastError: String? = null
)
