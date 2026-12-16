package com.ashwath.ffl.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.ashwath.ffl.data.model.TaskSeries

@Dao
interface TaskSeriesDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(series: TaskSeries): Long

    @Update
    suspend fun update(series: TaskSeries)

    @Query("SELECT * FROM task_series")
    suspend fun getAll(): List<TaskSeries>

    @Query("SELECT * FROM task_series WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): TaskSeries?

    @Query("UPDATE task_series SET filledThroughEpochDay = :day WHERE id = :id")
    suspend fun setFilledThrough(id: Long, day: Long)

    @Query("DELETE FROM task_series WHERE id = :id")
    suspend fun delete(id: Long)
}
