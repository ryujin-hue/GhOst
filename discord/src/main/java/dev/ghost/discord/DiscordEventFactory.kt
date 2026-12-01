package dev.ghost.discord

import dev.ghost.core.model.DiscordEventType
import dev.ghost.core.model.Instance
import dev.ghost.discord.model.DiscordEmbedBuilder
import dev.ghost.discord.model.DiscordWebhookPayload
import java.time.Instant

/**
 * Membina payload Discord Embed bagi setiap event.
 */
class DiscordEventFactory(
    private val appVersion: String = "dev"
) {

    fun payload(
        type: DiscordEventType,
        appLabel: String,
        description: String,
        extraFields: Map<String, String> = emptyMap(),
        timestampIso: String = Instant.now().toString()
    ): DiscordWebhookPayload {
        val builder = DiscordEmbedBuilder()
            .title(titleFor(type))
            .description(description)
            .color(type.color)
            .footer("GhOst $appVersion")
            .timestamp(timestampIso)
            .field("Aplikasi", appLabel, inline = true)
            .field("Event", type.eventName, inline = true)

        extraFields.forEach { (key, value) -> builder.field(key, value, inline = true) }

        return DiscordWebhookPayload(
            username = "GhOst",
            embeds = listOf(builder.build())
        )
    }

    fun payloadForInstance(
        type: DiscordEventType,
        instance: Instance,
        extraFields: Map<String, String> = emptyMap(),
        timestampIso: String = Instant.now().toString()
    ): DiscordWebhookPayload = payload(
        type = type,
        appLabel = instance.displayName,
        description = descriptionFor(type, instance),
        extraFields = extraFields + mapOf(
            "Package" to instance.packageName,
            "Instance ID" to instance.id.toString()
        ),
        timestampIso = timestampIso
    )

    private fun titleFor(type: DiscordEventType): String = when (type) {
        DiscordEventType.INSTANCE_STARTED -> "Instance mula berjalan"
        DiscordEventType.INSTANCE_STOPPED -> "Instance dihentikan"
        DiscordEventType.INSTANCE_CRASHED -> "Instance mengalami crash"
        DiscordEventType.APP_CLONED -> "Aplikasi berjaya di-clone"
        DiscordEventType.LIVE_VIEW_STARTED -> "Live View bermula"
        DiscordEventType.LIVE_VIEW_STOPPED -> "Live View berhenti"
        DiscordEventType.BACKUP_SUCCESS -> "Backup berjaya"
        DiscordEventType.BACKUP_FAILED -> "Backup gagal"
        DiscordEventType.UPDATE_AVAILABLE -> "Kemas kini tersedia"
    }

    private fun descriptionFor(type: DiscordEventType, instance: Instance): String = when (type) {
        DiscordEventType.INSTANCE_STARTED ->
            "Instance **${instance.displayName}** telah dimulakan dan sedia digunakan."

        DiscordEventType.INSTANCE_STOPPED ->
            "Instance **${instance.displayName}** telah dihentikan secara normal."

        DiscordEventType.INSTANCE_CRASHED ->
            "Instance **${instance.displayName}** terhenti secara tidak dijangka " +
                "(cratch count: ${instance.crashCount})."

        DiscordEventType.APP_CLONED ->
            "Aplikasi **${instance.appLabel}** telah di-clone sebagai instance baharu."

        DiscordEventType.LIVE_VIEW_STARTED ->
            "Preview langsung untuk **${instance.displayName}** dimulakan."

        DiscordEventType.LIVE_VIEW_STOPPED ->
            "Preview langsung untuk **${instance.displayName}** dihentikan."

        else -> "Event **${type.eventName}** untuk **${instance.displayName}**."
    }
}
