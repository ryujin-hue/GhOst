package dev.ghost.discord.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class DiscordEmbedField(
    val name: String,
    val value: String,
    val inline: Boolean = false
)

@Serializable
data class DiscordEmbedFooter(
    val text: String
)

@Serializable
data class DiscordEmbed(
    val title: String,
    val description: String? = null,
    val color: Int = 0x7C4DFF,
    val fields: List<DiscordEmbedField> = emptyList(),
    val footer: DiscordEmbedFooter? = null,
    val timestamp: String? = null,
    @SerialName("author") val author: DiscordEmbedAuthor? = null
)

@Serializable
data class DiscordEmbedAuthor(
    val name: String,
    @SerialName("icon_url") val iconUrl: String? = null
)

@Serializable
data class DiscordWebhookPayload(
    val username: String = "GhOst",
    @SerialName("avatar_url") val avatarUrl: String? = null,
    val content: String? = null,
    val embeds: List<DiscordEmbed> = emptyList()
)

/**
 * Pembina payload Discord Embed.
 */
class DiscordEmbedBuilder {
    private val fields = mutableListOf<DiscordEmbedField>()
    private var title: String = ""
    private var description: String? = null
    private var color: Int = 0x7C4DFF
    private var footerText: String? = null
    private var timestamp: String? = null

    fun title(value: String) = apply { title = value }
    fun description(value: String) = apply { description = value }
    fun color(value: Int) = apply { color = value }
    fun footer(value: String) = apply { footerText = value }
    fun timestamp(value: String) = apply { timestamp = value }

    fun field(name: String, value: String, inline: Boolean = false) = apply {
        fields += DiscordEmbedField(name, value, inline)
    }

    fun build(): DiscordEmbed = DiscordEmbed(
        title = title,
        description = description,
        color = color,
        fields = fields.toList(),
        footer = footerText?.let { DiscordEmbedFooter(it) },
        timestamp = timestamp
    )
}

internal val DiscordJson = Json {
    encodeDefaults = true
    explicitNulls = false
    ignoreUnknownKeys = true
}
