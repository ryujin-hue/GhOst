package dev.ghost.core.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Metadata aplikasi yang boleh di-clone.
 */
@Entity(
    tableName = "app_infos",
    indices = [Index(value = ["packageName"], unique = true)]
)
data class AppInfoEntity(
    @PrimaryKey
    val packageName: String,
    val label: String,
    val versionName: String?,
    val versionCode: Long,
    val minSdk: Int,
    val targetSdk: Int,
    val nativeAbis: List<String>,
    val isSystemApp: Boolean,
    val installedAt: Long,
    val iconPath: String?
)
