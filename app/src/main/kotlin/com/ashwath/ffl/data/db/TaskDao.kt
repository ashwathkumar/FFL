package com.ashwath.ffl.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.ashwath.ffl.data.model.AreaDoneTally
import com.ashwath.ffl.data.model.DoneStamp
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
     * Everything still to do. Bucketing into Today / Later today / Upcoming /
     * Anytime happens in the ViewModel — the volume is small, it turns on the
     * current minute, and one query keeps the joins in a single place.
     *
     * A repeat day that has gone by is not among it. Nobody did it, the app
     * has decided never to show it again, and it would otherwise be carried
     * out of the database and thrown away on every emission — of which there
     * is one every half-minute while the screen is open, forever, for each
     * day of every repeat anyone has ever missed.
     *
     * An undone one-off stays: arriving unmarked in a later day is the point
     * of it. Only a repeat expires, because today's is the one that counts.
     *
     * Nor is a list task that has not been scheduled or sent to Anytime.
     * That is what a list is for: somewhere to keep a body of work without
     * it arriving in the day, or in the bucket kept for loose odds and ends.
     * It leaves the list's gravity when given a date or marked Anytime, and
     * both of those are things a person has to do on purpose.
     */
    @Query("""
        SELECT tasks.*,
               areas.name AS areaName,
               assignments.tier AS areaTier,
               task_series.rule AS seriesRule,
               task_series.weekdays AS seriesWeekdays,
               task_series.dayOfMonth AS seriesDayOfMonth,
               task_lists.name AS listName,
               task_lists.colorArgb AS listColorArgb
        FROM tasks
        LEFT JOIN areas ON areas.id = tasks.areaId
        LEFT JOIN task_lists ON task_lists.id = tasks.listId
        LEFT JOIN assignments
               ON assignments.areaId = tasks.areaId
              AND assignments.periodId = :periodId
        LEFT JOIN task_series ON task_series.id = tasks.seriesId
        WHERE tasks.completedAtMs IS NULL
          AND (tasks.seriesId IS NULL
               OR tasks.dueEpochDay IS NULL
               OR tasks.dueEpochDay >= :today)
          AND (tasks.listId IS NULL
               OR tasks.dueEpochDay IS NOT NULL
               OR tasks.anytime = 1)
        ORDER BY tasks.dueEpochDay ASC, tasks.startMinuteOfDay ASC,
                 tasks.sortOrder ASC, tasks.createdAtMs ASC
    """)
    fun observeOpen(periodId: Long, today: Long): Flow<List<TaskWithArea>>

    /**
     * Everything in one list, finished or not, for the list's own screen.
     *
     * No date filter and no [observeOpen]-style exclusions: this is the one
     * place that shows a list whole, which is what makes it safe for the
     * rest of the app to leave its contents alone.
     */
    @Query("""
        SELECT tasks.*,
               areas.name AS areaName,
               assignments.tier AS areaTier,
               task_series.rule AS seriesRule,
               task_series.weekdays AS seriesWeekdays,
               task_series.dayOfMonth AS seriesDayOfMonth,
               task_lists.name AS listName,
               task_lists.colorArgb AS listColorArgb
        FROM tasks
        LEFT JOIN areas ON areas.id = tasks.areaId
        LEFT JOIN task_lists ON task_lists.id = tasks.listId
        LEFT JOIN assignments
               ON assignments.areaId = tasks.areaId
              AND assignments.periodId = :periodId
        LEFT JOIN task_series ON task_series.id = tasks.seriesId
        WHERE tasks.listId = :listId
        ORDER BY tasks.completedAtMs IS NOT NULL ASC,
                 tasks.sortOrder ASC, tasks.createdAtMs ASC
    """)
    fun observeInList(periodId: Long, listId: Long): Flow<List<TaskWithArea>>

    /**
     * Throws away the tasks of a list that live nowhere else.
     *
     * A dated task, or one that was put in Anytime on purpose, is visible
     * outside the list and is left alone — deleting something off next
     * Friday because a list it also belonged to went away would be the app
     * destroying work nobody asked it to.
     */
    @Query("""
        DELETE FROM tasks
        WHERE listId = :listId
          AND dueEpochDay IS NULL
          AND anytime = 0
    """)
    suspend fun deleteListOnlyTasks(listId: Long): Int

    /** Open tasks of a list that live nowhere else, for cancelling alarms. */
    @Query("""
        SELECT * FROM tasks
        WHERE listId = :listId AND dueEpochDay IS NULL AND anytime = 0
    """)
    suspend fun listOnlyTasks(listId: Long): List<Task>

    @Query("SELECT COUNT(*) FROM tasks WHERE listId = :listId")
    suspend fun countInList(listId: Long): Int

    /** Cuts the survivors loose once their list is gone. */
    @Query("UPDATE tasks SET listId = NULL WHERE listId = :listId")
    suspend fun detachFromList(listId: Long)

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM tasks WHERE listId = :listId")
    suspend fun maxSortOrderInList(listId: Long): Int

    /** Tasks with a reminder still ahead of them, for rescheduling after a reboot. */
    @Query("SELECT * FROM tasks WHERE completedAtMs IS NULL AND remindAtMs IS NOT NULL AND remindAtMs > :nowMs")
    suspend fun getPendingReminders(nowMs: Long): List<Task>

    /**
     * How much the day holds, for the digest.
     *
     * Every one of the day's occurrences counts, whatever time window it sits
     * in — a 7:30 digest that said "nothing scheduled" because the morning's
     * windows had not opened yet would simply be wrong. Earlier days only carry
     * forward if they are not part of a repeat; a repeat's missed day does not
     * follow you around.
     *
     * What you asked not to count never counts. The baseline you keep anyway
     * belongs in the day without padding the number reported back to you.
     */
    @Query("""
        SELECT COUNT(*) FROM tasks
        WHERE completedAtMs IS NULL
          AND countsTowardDay = 1
          AND dueEpochDay IS NOT NULL
          AND (dueEpochDay = :day OR (dueEpochDay < :day AND seriesId IS NULL))
    """)
    suspend fun countDueBy(day: Long): Int

    /**
     * What was finished per area between two instants, for a period review.
     *
     * Tasks marked as not counting toward the day are left out. Brushing your
     * teeth every night for a quarter is ninety rows, and a review that opens
     * with "Sleep: 90" has buried three months of writing underneath it. The
     * flag already means "baseline, not progress" everywhere else.
     *
     * Untagged tasks group under a null areaId, which is a row worth keeping:
     * the totals would otherwise be quietly smaller than the quarter felt.
     */
    /**
     * Every day that still has something open on it.
     *
     * Only which days, never how many. A dot under the 21st says there is
     * already something there, which is worth knowing while you pick a day;
     * a number would be a score for a day that has not happened yet.
     */
    @Query(
        "SELECT DISTINCT dueEpochDay FROM tasks " +
            "WHERE dueEpochDay IS NOT NULL AND completedAtMs IS NULL"
    )
    fun observeOpenDueDays(): Flow<List<Long>>

    @Query("""
        SELECT tasks.areaId AS areaId,
               COUNT(*) AS doneCount,
               MAX(tasks.completedAtMs) AS lastDoneAtMs
        FROM tasks
        WHERE tasks.completedAtMs IS NOT NULL
          AND tasks.completedAtMs >= :fromMs
          AND tasks.completedAtMs < :toMs
          AND tasks.countsTowardDay = 1
        GROUP BY tasks.areaId
    """)
    suspend fun doneTallyBetween(fromMs: Long, toMs: Long): List<AreaDoneTally>

    /**
     * Every finished thing in a stretch of time, with no aggregation.
     *
     * The mirror needs the same rows the review tallies, but arranged by week
     * as well as by area, so it takes them unrolled and buckets them against
     * the calendar. Same two exclusions as the tally: the flag means
     * "baseline, not progress" here too, and an untagged row still counts.
     */
    @Query("""
        SELECT tasks.areaId AS areaId,
               tasks.listId AS listId,
               tasks.completedAtMs AS completedAtMs
        FROM tasks
        WHERE tasks.completedAtMs IS NOT NULL
          AND tasks.completedAtMs >= :fromMs
          AND tasks.completedAtMs < :toMs
          AND tasks.countsTowardDay = 1
        ORDER BY tasks.completedAtMs ASC
    """)
    suspend fun doneStampsBetween(fromMs: Long, toMs: Long): List<DoneStamp>

    /**
     * Forgets the days of a repeat that went by untouched.
     *
     * Nothing displays these. The query behind the day already steps over
     * them, so the only question they could ever answer is how many times
     * something was scheduled and skipped — the denominator in "you did 2 of
     * 5". Keeping rows forever to support a number we have decided never to
     * show is how a database grows on behalf of a feature nobody wants.
     *
     * A one-off is left alone. Arriving unmarked in a later day is the whole
     * point of one; only a repeat expires, because today's is the one that
     * counts.
     */
    @Query("""
        DELETE FROM tasks
        WHERE seriesId IS NOT NULL
          AND completedAtMs IS NULL
          AND dueEpochDay IS NOT NULL
          AND dueEpochDay < :today
    """)
    suspend fun forgetMissedRepeatDays(today: Long): Int

    /** The area a task is tagged with, for giving a reminder some context. */
    @Query("SELECT areas.name FROM tasks LEFT JOIN areas ON areas.id = tasks.areaId WHERE tasks.id = :id")
    suspend fun areaNameFor(id: Long): String?

    @Query("UPDATE tasks SET remindAtMs = NULL WHERE id = :id")
    suspend fun clearReminder(id: Long)

    /** Days a series already has a row for, so filling never doubles up. */
    @Query("SELECT dueEpochDay FROM tasks WHERE seriesId = :seriesId AND dueEpochDay >= :fromDay")
    suspend fun occurrenceDaysFor(seriesId: Long, fromDay: Long): List<Long>

    /** Open occurrences from [fromDay] on, for carrying an edit forward. */
    @Query("""
        SELECT * FROM tasks
        WHERE seriesId = :seriesId AND completedAtMs IS NULL AND dueEpochDay >= :fromDay
    """)
    suspend fun openOccurrencesFrom(seriesId: Long, fromDay: Long): List<Task>

    @Query("""
        DELETE FROM tasks
        WHERE seriesId = :seriesId AND completedAtMs IS NULL AND dueEpochDay >= :fromDay
    """)
    suspend fun deleteOpenOccurrencesFrom(seriesId: Long, fromDay: Long)

    /**
     * Cuts finished days loose from a series that is going away, so what you
     * did keeps its place even when the repeat does not.
     */
    @Query("UPDATE tasks SET seriesId = NULL WHERE seriesId = :seriesId")
    suspend fun detachFromSeries(seriesId: Long)

    /** What you finished since [sinceMs] — the day's mirror, not a score. */
    @Query("""
        SELECT tasks.*,
               areas.name AS areaName,
               assignments.tier AS areaTier,
               task_series.rule AS seriesRule,
               task_series.weekdays AS seriesWeekdays,
               task_series.dayOfMonth AS seriesDayOfMonth,
               task_lists.name AS listName,
               task_lists.colorArgb AS listColorArgb
        FROM tasks
        LEFT JOIN areas ON areas.id = tasks.areaId
        LEFT JOIN task_lists ON task_lists.id = tasks.listId
        LEFT JOIN assignments
               ON assignments.areaId = tasks.areaId
              AND assignments.periodId = :periodId
        LEFT JOIN task_series ON task_series.id = tasks.seriesId
        WHERE tasks.completedAtMs >= :sinceMs
        ORDER BY tasks.completedAtMs DESC
    """)
    fun observeDoneSince(periodId: Long, sinceMs: Long): Flow<List<TaskWithArea>>
}
