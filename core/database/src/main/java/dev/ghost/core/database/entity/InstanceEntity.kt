package dev.ghost.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import dev.ghost.core.model.Instance
import dev.ghost.core.model.InstanceStatus

/**
 * Entity Room bagi instance aplikasi maya.
 */
@Entity(
    tableName = "instances",
    indices = [
        Index(value = ["packageName"]),
        Index(value = ["status"]),
        Index(value = ["groupId"])
    ]
)
data class InstanceEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val packageName: String,
    val appLabel: String,
    val userHandle: Int,
    val cloneIndex: Int,
    val status: InstanceStatus,
    val groupId: Long?,
    val displayName: String,
    val dataDir: String,
    val createdAt: Long,
    val lastStartedAt: Long?,
    val lastStoppedAt: Long?,
    val crashCount: Int,
    val autoRestart: Boolean,
    val maxAutoRestarts: Int,
    val pinned: Boolean,
    val isLocked: Boolean
)
