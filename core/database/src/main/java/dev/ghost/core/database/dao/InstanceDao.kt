package dev.ghost.core.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import dev.ghost.core.database.entity.InstanceEntity
import dev.ghost.core.model.InstanceStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface InstanceDao {

    @Query("SELECT * FROM instances ORDER BY pinned DESC, displayName ASC")
    fun observeAll(): Flow<List<InstanceEntity>>

    @Query("SELECT * FROM instances WHERE groupId = :groupId ORDER BY displayName ASC")
    fun observeByGroup(groupId: Long): Flow<List<InstanceEntity>>

    @Query("SELECT * FROM instances WHERE id = :id")
    fun observeById(id: Long): Flow<InstanceEntity?>

    @Query("SELECT * FROM instances WHERE id = :id")
    suspend fun getById(id: Long): InstanceEntity?

    @Query("SELECT * FROM instances WHERE packageName = :packageName")
    suspend fun getByPackage(packageName: String): List<InstanceEntity>

    @Query("SELECT COUNT(*) FROM instances WHERE packageName = :packageName")
    suspend fun countByPackage(packageName: String): Int

    @Query("SELECT * FROM instances WHERE status = :status")
    suspend fun getByStatus(status: InstanceStatus): List<InstanceEntity>

    @Query("SELECT MAX(cloneIndex) FROM instances WHERE packageName = :packageName")
    suspend fun maxCloneIndex(packageName: String): Int?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: InstanceEntity): Long

    @Update
    suspend fun update(entity: InstanceEntity)

    @Delete
    suspend fun delete(entity: InstanceEntity)

    @Query("DELETE FROM instances WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE instances SET status = :status, lastStartedAt = :timestamp WHERE id = :id")
    suspend fun updateStatus(id: Long, status: InstanceStatus, timestamp: Long)

    @Query("UPDATE instances SET crashCount = crashCount + 1, status = :status WHERE id = :id")
    suspend fun registerCrash(id: Long, status: InstanceStatus)

    @Query("UPDATE instances SET groupId = :groupId WHERE id = :id")
    suspend fun assignGroup(id: Long, groupId: Long?)

    @Query("UPDATE instances SET pinned = :pinned WHERE id = :id")
    suspend fun setPinned(id: Long, pinned: Boolean)
}
