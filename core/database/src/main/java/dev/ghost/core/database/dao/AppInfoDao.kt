package dev.ghost.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import dev.ghost.core.database.entity.AppInfoEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AppInfoDao {

    @Query("SELECT * FROM app_infos ORDER BY label ASC")
    fun observeAll(): Flow<List<AppInfoEntity>>

    @Query("SELECT * FROM app_infos WHERE packageName = :packageName")
    suspend fun getByPackage(packageName: String): AppInfoEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: AppInfoEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<AppInfoEntity>)

    @Query("DELETE FROM app_infos WHERE packageName = :packageName")
    suspend fun delete(packageName: String)
}
