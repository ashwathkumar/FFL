package com.ashwath.ffl.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.ashwath.ffl.data.model.TaskList
import com.ashwath.ffl.data.model.TaskListSummary
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskListDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(list: TaskList): Long

    @Update
    suspend fun update(list: TaskList)

    @Query("SELECT * FROM task_lists WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): TaskList?

    @Query("SELECT * FROM task_lists WHERE id = :id LIMIT 1")
    fun observeById(id: Long): Flow<TaskList?>

    @Query("DELETE FROM task_lists WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM task_lists")
    suspend fun maxSortOrder(): Int

    /** Every list, in board order, for a screen that joins to them itself. */
    @Query("SELECT * FROM task_lists ORDER BY sortOrder ASC, name COLLATE NOCASE ASC")
    suspend fun getAll(): List<TaskList>

    /**
     * Every list, with what is still open in it.
     *
     * Open only. A list carries no record of how much of it is behind you,
     * because "7 of 20" is the shape this app refuses, and the screen renders
     * a zero as nothing at all.
     */
    @Query("""
        SELECT task_lists.*,
               COUNT(tasks.id) AS openCount
        FROM task_lists
        LEFT JOIN tasks
               ON tasks.listId = task_lists.id
              AND tasks.completedAtMs IS NULL
        GROUP BY task_lists.id
        ORDER BY task_lists.sortOrder ASC, task_lists.name COLLATE NOCASE ASC
    """)
    fun observeSummaries(): Flow<List<TaskListSummary>>
}
