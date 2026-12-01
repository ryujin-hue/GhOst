package dev.ghost.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import dev.ghost.core.database.entity.NotificationEventEntity
import dev.ghost.core.model.NotificationDeliveryStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface NotificationEventDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: NotificationEventEntity): Long

    @Update
    suspend fun update(entity: NotificationEventEntity)

    @Query(
        "SELECT * FROM notification_events " +
            "WHERE status = :status AND nextAttemptAt <= :now " +
            "ORDER BY createdAt ASC LIMIT :limit"
    )
    suspend fun claimPending(
        status: NotificationDeliveryStatus = NotificationDeliveryStatus.PENDING,
        now: Long,
        limit: Int = 20
    ): List<NotificationEventEntity>

    @Query("SELECT * FROM notification_events WHERE id = :id")
    suspend fun getById(id: Long): NotificationEventEntity?

    @Query("SELECT * FROM notification_events ORDER BY createdAt DESC LIMIT :limit")
    fun observeRecent(limit: Int = 100): Flow<List<NotificationEventEntity>>

    @Query("UPDATE notification_events SET status = :status, sentAt = :sentAt WHERE id = :id")
    suspend fun markSent(id: Long, status: NotificationDeliveryStatus, sentAt: Long)

    @Query(
        "UPDATE notification_events SET attempts = attempts + 1, lastError = :error, " +
            "nextAttemptAt = :nextAttemptAt WHERE id = :id"
    )
    suspend fun markRetry(id: Long, error: String, nextAttemptAt: Long)

    @Query("UPDATE notification_events SET status = :status, lastError = :error WHERE id = :id")
    suspend fun markFailed(id: Long, status: NotificationDeliveryStatus, error: String)

    @Query("DELETE FROM notification_events WHERE createdAt < :before")
    suspend fun purgeOlderThan(before: Long)
}
