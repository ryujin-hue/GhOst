package dev.ghost.discord

import dev.ghost.core.model.DiscordEventType
import dev.ghost.core.model.Instance
import dev.ghost.discord.model.DiscordEmbedBuilder
import dev.ghost.discord.model.DiscordWebhookPayload
import java.time.Instant

/**
 * Builds the Discord embed payload for each event type.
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
            .field("App", appLabel, inline = true)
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
        DiscordEventType.INSTANCE_STARTED -> "Instance started"
        DiscordEventType.INSTANCE_STOPPED -> "Instance stopped"
        DiscordEventType.INSTANCE_CRASHED -> "Instance crashed"
        DiscordEventType.APP_CLONED -> "App cloned"
        DiscordEventType.LIVE_VIEW_STARTED -> "Live View started"
        DiscordEventType.LIVE_VIEW_STOPPED -> "Live View stopped"
        DiscordEventType.BACKUP_SUCCESS -> "Backup succeeded"
        DiscordEventType.BACKUP_FAILED -> "Backup failed"
        DiscordEventType.UPDATE_AVAILABLE -> "Update available"
    }

    private fun descriptionFor(type: DiscordEventType, instance: Instance): String = when (type) {
        DiscordEventType.INSTANCE_STARTED ->
            "Instance **${instance.displayName}** was started and is ready to use."

        DiscordEventType.INSTANCE_STOPPED ->
            "Instance **${instance.displayName}** stopped normally."

        DiscordEventType.INSTANCE_CRASHED ->
            "Instance **${instance.displayName}** stopped unexpectedly " +
                "(crash count: ${instance.crashCount})."

        DiscordEventType.APP_CLONED ->
            "App **${instance.appLabel}** was cloned as a new instance."

        DiscordEventType.LIVE_VIEW_STARTED ->
            "Live preview for **${instance.displayName}** started."

        DiscordEventType.LIVE_VIEW_STOPPED ->
            "Live preview for **${instance.displayName}** stopped."

        else -> "Event **${type.eventName}** for **${instance.displayName}**."
    }
}
