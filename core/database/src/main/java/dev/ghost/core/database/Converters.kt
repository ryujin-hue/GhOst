package dev.ghost.core.database

import androidx.room.TypeConverter
import dev.ghost.core.model.DiscordEventType

/**
 * Penukar untuk koleksi enum yang disimpan sebagai teks.
 */
class Converters {
    @TypeConverter
    fun fromEventSet(values: Set<DiscordEventType>): String =
        values.joinToString(",") { it.eventName }

    @TypeConverter
    fun toEventSet(value: String): Set<DiscordEventType> =
        value.split(",")
            .mapNotNull { it.trim().takeIf { name -> name.isNotEmpty() } }
            .mapNotNull { DiscordEventType.fromEventName(it) }
            .toSet()

    @TypeConverter
    fun fromStringList(values: List<String>): String = values.joinToString(",")

    @TypeConverter
    fun toStringList(value: String): List<String> =
        value.split(",").map { it.trim() }.filter { it.isNotEmpty() }
}
