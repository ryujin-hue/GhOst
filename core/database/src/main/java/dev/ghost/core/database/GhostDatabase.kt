package dev.ghost.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import dev.ghost.core.database.dao.AppInfoDao
import dev.ghost.core.database.dao.InstanceDao
import dev.ghost.core.database.dao.LiveViewSessionDao
import dev.ghost.core.database.dao.NotificationEventDao
import dev.ghost.core.database.dao.WebhookConfigDao
import dev.ghost.core.database.entity.AppInfoEntity
import dev.ghost.core.database.entity.InstanceEntity
import dev.ghost.core.database.entity.LiveViewSessionEntity
import dev.ghost.core.database.entity.NotificationEventEntity
import dev.ghost.core.database.entity.WebhookConfigEntity

@Database(
    entities = [
        InstanceEntity::class,
        AppInfoEntity::class,
        NotificationEventEntity::class,
        WebhookConfigEntity::class,
        LiveViewSessionEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class GhostDatabase : RoomDatabase() {
    abstract fun instanceDao(): InstanceDao
    abstract fun appInfoDao(): AppInfoDao
    abstract fun notificationEventDao(): NotificationEventDao
    abstract fun webhookConfigDao(): WebhookConfigDao
    abstract fun liveViewSessionDao(): LiveViewSessionDao

    companion object {
        const val NAME = "ghost.db"
    }
}
