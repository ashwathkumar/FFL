package com.ashwath.ffl.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.ashwath.ffl.data.model.Area
import kotlinx.coroutines.flow.Flow

@Dao
interface AreaDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(area: Area): Long

    @Update
    suspend fun update(area: Area)

    @Query("SELECT * FROM areas WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): Area?

    @Query("SELECT * FROM areas WHERE archivedAtMs IS NULL ORDER BY name COLLATE NOCASE ASC")
    fun observeActive(): Flow<List<Area>>

    @Query("SELECT COUNT(*) FROM areas")
    suspend fun count(): Int

    @Query("UPDATE areas SET archivedAtMs = :nowMs WHERE id = :id")
    suspend fun archive(id: Long, nowMs: Long)
}
