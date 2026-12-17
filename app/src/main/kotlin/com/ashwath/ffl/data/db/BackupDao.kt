package com.ashwath.ffl.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import com.ashwath.ffl.data.model.Area
import com.ashwath.ffl.data.model.Assignment
import com.ashwath.ffl.data.model.LowCapacitySpan
import com.ashwath.ffl.data.model.Period
import com.ashwath.ffl.data.model.Task
import com.ashwath.ffl.data.model.TaskList
import com.ashwath.ffl.data.model.TaskSeries

/**
 * Every row, out and back in again.
 *
 * Deliberately separate from the feature DAOs. Those are shaped by what a
 * screen needs — joined, filtered, ordered. A backup wants the opposite: the
 * plain tables, nothing dropped, so that what comes back is what went in.
 */
@Dao
abstract class BackupDao {

    @Query("SELECT * FROM areas ORDER BY id")
    abstract suspend fun areas(): List<Area>

    @Query("SELECT * FROM periods ORDER BY id")
    abstract suspend fun periods(): List<Period>

    @Query("SELECT * FROM assignments ORDER BY periodId, areaId")
    abstract suspend fun assignments(): List<Assignment>

    @Query("SELECT * FROM low_capacity_spans ORDER BY id")
    abstract suspend fun lowCapacitySpans(): List<LowCapacitySpan>

    @Query("SELECT * FROM task_series ORDER BY id")
    abstract suspend fun series(): List<TaskSeries>

    @Query("SELECT * FROM task_lists ORDER BY id")
    abstract suspend fun lists(): List<TaskList>

    @Query("SELECT * FROM tasks ORDER BY id")
    abstract suspend fun tasks(): List<Task>

    @Insert abstract suspend fun insertAreas(rows: List<Area>)
    @Insert abstract suspend fun insertPeriods(rows: List<Period>)
    @Insert abstract suspend fun insertAssignments(rows: List<Assignment>)
    @Insert abstract suspend fun insertLowCapacitySpans(rows: List<LowCapacitySpan>)
    @Insert abstract suspend fun insertSeries(rows: List<TaskSeries>)
    @Insert abstract suspend fun insertTasks(rows: List<Task>)
    @Insert abstract suspend fun insertLists(rows: List<TaskList>)

    @Query("DELETE FROM tasks") abstract suspend fun clearTasks()
    @Query("DELETE FROM task_lists") abstract suspend fun clearLists()
    @Query("DELETE FROM task_series") abstract suspend fun clearSeries()
    @Query("DELETE FROM assignments") abstract suspend fun clearAssignments()
    @Query("DELETE FROM low_capacity_spans") abstract suspend fun clearLowCapacitySpans()
    @Query("DELETE FROM periods") abstract suspend fun clearPeriods()
    @Query("DELETE FROM areas") abstract suspend fun clearAreas()

    /**
     * Throws the lot away and puts [snapshot] in its place, in one transaction.
     *
     * Replace rather than merge, and not for want of effort: the ids in the
     * file are the ids the file's own rows point at. Merging would have to
     * renumber every collision and chase the references — periods, areas,
     * assignments, series, tasks — and a half-applied merge is a worse state
     * than either of the two it came from. A restore is for the device that
     * lost its data; wholesale is what that device wants.
     *
     * Insert order follows the foreign keys: areas and periods before the
     * assignments that point at them, and before the series and tasks tagged
     * with an area.
     */
    @Transaction
    open suspend fun replaceAll(snapshot: BackupRows) {
        clearTasks()
        clearLists()
        clearSeries()
        clearAssignments()
        clearLowCapacitySpans()
        clearPeriods()
        clearAreas()

        insertAreas(snapshot.areas)
        insertPeriods(snapshot.periods)
        insertAssignments(snapshot.assignments)
        insertLowCapacitySpans(snapshot.lowCapacitySpans)
        insertSeries(snapshot.series)
        insertLists(snapshot.lists)
        insertTasks(snapshot.tasks)
    }

    @Transaction
    open suspend fun readAll(): BackupRows = BackupRows(
        areas = areas(),
        periods = periods(),
        assignments = assignments(),
        lowCapacitySpans = lowCapacitySpans(),
        series = series(),
        lists = lists(),
        tasks = tasks()
    )

    /**
     * Whether this install has anything a person put here.
     *
     * A seeded first period does not count — that is the app's doing, not
     * theirs — which is what lets a restore run after one has been laid down.
     */
    @Transaction
    open suspend fun looksUntouched(): Boolean =
        areas().isEmpty() && tasks().isEmpty() && series().isEmpty() &&
            lists().isEmpty() && lowCapacitySpans().isEmpty() &&
            periods().none { it.closedAtMs != null }
}

/** Every table at one moment, in dependency order. */
data class BackupRows(
    val areas: List<Area> = emptyList(),
    val periods: List<Period> = emptyList(),
    val assignments: List<Assignment> = emptyList(),
    val lowCapacitySpans: List<LowCapacitySpan> = emptyList(),
    val series: List<TaskSeries> = emptyList(),
    val lists: List<TaskList> = emptyList(),
    val tasks: List<Task> = emptyList()
) {
    val isEmpty: Boolean
        get() = areas.isEmpty() && periods.isEmpty() && assignments.isEmpty() &&
            lowCapacitySpans.isEmpty() && series.isEmpty() && lists.isEmpty() &&
            tasks.isEmpty()
}
