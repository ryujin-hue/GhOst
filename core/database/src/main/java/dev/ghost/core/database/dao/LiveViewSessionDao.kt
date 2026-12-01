package dev.ghost.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import dev.ghost.core.database.entity.LiveViewSessionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LiveViewSessionDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: LiveViewSessionEntity): Long

    @Query("SELECT * FROM live_view_sessions WHERE id = :id")
    suspend fun getById(id: Long): LiveViewSessionEntity?

    @Query("SELECT * FROM live_view_sessions WHERE endedAt IS NULL")
    fun observeActive(): Flow<List<LiveViewSessionEntity>>

    @Query("SELECT * FROM live_view_sessions ORDER BY startedAt DESC LIMIT :limit")
    fun observeRecent(limit: Int = 50): Flow<List<LiveViewSessionEntity>>

    @Query("UPDATE live_view_sessions SET endedAt = :endedAt WHERE id = :id")
    suspend fun close(id: Long, endedAt: Long)

    @Query("UPDATE live_view_sessions SET isPaused = :paused WHERE id = :id")
    suspend fun setPaused(id: Long, paused: Boolean)

    @Query("UPDATE live_view_sessions SET inputEvents = inputEvents + 1 WHERE id = :id")
    suspend fun incrementInputEvents(id: Long)
}
