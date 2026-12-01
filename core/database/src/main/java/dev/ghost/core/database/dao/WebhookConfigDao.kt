package dev.ghost.core.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import dev.ghost.core.database.entity.WebhookConfigEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WebhookConfigDao {

    @Query("SELECT * FROM webhook_configs ORDER BY label ASC")
    fun observeAll(): Flow<List<WebhookConfigEntity>>

    @Query("SELECT * FROM webhook_configs WHERE isEnabled = 1")
    suspend fun getEnabled(): List<WebhookConfigEntity>

    @Query("SELECT * FROM webhook_configs WHERE id = :id")
    suspend fun getById(id: Long): WebhookConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: WebhookConfigEntity): Long

    @Update
    suspend fun update(entity: WebhookConfigEntity)

    @Delete
    suspend fun delete(entity: WebhookConfigEntity)

    @Query("UPDATE webhook_configs SET lastSuccessAt = :timestamp, lastErrorAt = NULL, lastErrorMessage = NULL WHERE id = :id")
    suspend fun markSuccess(id: Long, timestamp: Long)

    @Query("UPDATE webhook_configs SET lastErrorAt = :timestamp, lastErrorMessage = :message WHERE id = :id")
    suspend fun markError(id: Long, timestamp: Long, message: String)
}
