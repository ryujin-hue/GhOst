package dev.ghost.core.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Sejarah sesi Live View.
 */
@Entity(
    tableName = "live_view_sessions",
    indices = [Index(value = ["instanceId"]), Index(value = ["startedAt"])]
)
data class LiveViewSessionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val instanceId: Long,
    val displayId: Int,
    val width: Int,
    val height: Int,
    val densityDpi: Int,
    val fps: Int,
    val startedAt: Long,
    val endedAt: Long?,
    val isPaused: Boolean,
    val inputEvents: Int
)
