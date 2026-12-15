package com.ashwath.ffl.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.ashwath.ffl.data.model.Task
import com.ashwath.ffl.data.model.TaskWithArea
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(task: Task): Long

    @Update
    suspend fun update(task: Task)

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM tasks WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): Task?

    @Query("UPDATE tasks SET completedAtMs = :completedAtMs WHERE id = :id")
    suspend fun setCompleted(id: Long, completedAtMs: Long?)

    /**
     * Everything still to do. Bucketing into Today / Upcoming / Anytime happens
     * in the ViewModel — the volume is small and one query keeps the period
     * join in a single place.
     */
    @Query("""
        SELECT tasks.*,
               areas.name AS areaName,
               assignments.tier AS areaTier
        FROM tasks
        LEFT JOIN areas ON areas.id = tasks.areaId
        LEFT JOIN assignments
               ON assignments.areaId = tasks.areaId
              AND assignments.periodId = :periodId
        WHERE tasks.completedAtMs IS NULL
        ORDER BY tasks.dueEpochDay ASC, tasks.sortOrder ASC, tasks.createdAtMs ASC
    """)
    fun observeOpen(periodId: Long): Flow<List<TaskWithArea>>

    /** Tasks with a reminder still ahead of them, for rescheduling after a reboot. */
    @Query("SELECT * FROM tasks WHERE completedAtMs IS NULL AND remindAtMs IS NOT NULL AND remindAtMs > :nowMs")
    suspend fun getPendingReminders(nowMs: Long): List<Task>

    @Query("SELECT COUNT(*) FROM tasks WHERE completedAtMs IS NULL AND dueEpochDay IS NOT NULL AND dueEpochDay <= :day")
    suspend fun countDueBy(day: Long): Int

    /** The area a task is tagged with, for giving a reminder some context. */
    @Query("SELECT areas.name FROM tasks LEFT JOIN areas ON areas.id = tasks.areaId WHERE tasks.id = :id")
    suspend fun areaNameFor(id: Long): String?

    @Query("UPDATE tasks SET remindAtMs = NULL WHERE id = :id")
    suspend fun clearReminder(id: Long)

    /** What you finished since [sinceMs] — the day's mirror, not a score. */
    @Query("""
        SELECT tasks.*,
               areas.name AS areaName,
               assignments.tier AS areaTier
        FROM tasks
        LEFT JOIN areas ON areas.id = tasks.areaId
        LEFT JOIN assignments
               ON assignments.areaId = tasks.areaId
              AND assignments.periodId = :periodId
        WHERE tasks.completedAtMs >= :sinceMs
        ORDER BY tasks.completedAtMs DESC
    """)
    fun observeDoneSince(periodId: Long, sinceMs: Long): Flow<List<TaskWithArea>>
}
