package com.ashwath.ffl.data.repository

import androidx.room.withTransaction
import com.ashwath.ffl.data.db.AssignmentDao
import com.ashwath.ffl.data.db.FflDatabase
import com.ashwath.ffl.data.db.LowCapacityDao
import com.ashwath.ffl.data.db.PeriodDao
import com.ashwath.ffl.data.db.TaskDao
import com.ashwath.ffl.data.model.AreaReview
import com.ashwath.ffl.data.model.Assignment
import com.ashwath.ffl.data.model.LowCapacitySpan
import com.ashwath.ffl.data.model.Period
import com.ashwath.ffl.data.model.PeriodReview
import com.ashwath.ffl.data.model.Tier
import com.ashwath.ffl.surfaces.AmbientSurfaces
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Closing a period, and the look back that goes with it.
 *
 * The look back exists to serve the re-sort, not the other way round. The
 * valuable half of a period boundary is the question "what matters now"; the
 * history is there so that question is asked with something in front of you
 * rather than from memory.
 */
@Singleton
class ReviewRepository @Inject constructor(
    private val database: FflDatabase,
    private val periodDao: PeriodDao,
    private val assignmentDao: AssignmentDao,
    private val taskDao: TaskDao,
    private val lowCapacityDao: LowCapacityDao,
    private val surfaces: AmbientSurfaces
) {

    /**
     * Gathers what the open period has to show, without changing anything.
     *
     * Safe to leave: nothing here writes, so backing out of a review costs
     * nothing and leaves no half-closed period behind.
     */
    suspend fun reviewOfOpenPeriod(now: Long = System.currentTimeMillis()): PeriodReview? {
        val period = periodDao.getOpen() ?: return null
        val from = startOfDayMs(period.startDate)
        // An open period runs to this moment even when its last day is behind
        // us: work done in the overrun belongs to the period still holding it.
        val to = maxOf(now, from)

        val tallies = taskDao.doneTallyBetween(from, to).associateBy { it.areaId }
        val board = assignmentDao.getBoardForPeriod(period.id)

        return PeriodReview(
            period = period,
            areas = board.map { assignment ->
                val tally = tallies[assignment.area.id]
                AreaReview(
                    assignment = assignment,
                    doneCount = tally?.doneCount ?: 0,
                    lastDoneAtMs = tally?.lastDoneAtMs
                )
            },
            untaggedDone = tallies[null]?.doneCount ?: 0,
            easedOffDays = easedOffDays(from, to),
            // The planned period, with only the start of its successor
            // moved: an early close must not shrink the next period to the
            // few days this one actually ran.
            next = Period.following(period, closingEndDay(period) + 1)
        )
    }

    /**
     * Closes the open period and opens the one after it.
     *
     * [tiers] is where each area lands in the new period, keyed by area id;
     * anything left out carries its current tier forward. Intentions come
     * across as well — losing a sentence someone wrote is worse than showing
     * them one that has gone stale, and the board can edit it in a tap.
     *
     * [next] is the period to open, as the review last showed it. Its name
     * and length are the user's; only its start is overruled, because
     * periods are contiguous and that is not a preference.
     *
     * All of it in one transaction. A period closed without its successor, or
     * a successor with no areas on it, is a worse state than either end of
     * the operation.
     */
    suspend fun close(
        notes: String?,
        tiers: Map<Long, Tier> = emptyMap(),
        next: Period? = null,
        today: LocalDate = LocalDate.now()
    ): Period? {
        val closed = database.withTransaction {
            val period = periodDao.getOpen() ?: return@withTransaction null
            val board = assignmentDao.getBoardForPeriod(period.id)

            val closing = period.copy(
                closedAtMs = System.currentTimeMillis(),
                reviewNotes = notes?.trim()?.ifBlank { null },
                endEpochDay = closingEndDay(period, today)
            )
            periodDao.update(closing)

            // Whatever the review ended up showing, which is the proposal
            // only until someone edits it. Its start is pinned to the day
            // after this one ends either way: a gap or an overlap is not
            // something to let through on the strength of a stale preview.
            val proposed = next ?: Period.following(period, closing.endEpochDay + 1)
            val wanted = proposed.copy(
                id = 0,
                closedAtMs = null,
                reviewNotes = null,
                startEpochDay = closing.endEpochDay + 1
            )
            val following = wanted.copy(
                endEpochDay = maxOf(wanted.endEpochDay, wanted.startEpochDay)
            )
            val nextId = periodDao.insert(following)
            assignmentDao.upsertAll(
                board.map { assignment ->
                    Assignment(
                        periodId = nextId,
                        areaId = assignment.area.id,
                        tier = tiers[assignment.area.id] ?: assignment.tier,
                        intention = assignment.intention,
                        sortOrder = assignment.sortOrder
                    )
                }
            )

            // Housekeeping that belongs to a boundary rather than to a
            // background job: the days of a repeat nobody got to are gone,
            // and with them the only number this app refuses to compute.
            taskDao.forgetMissedRepeatDays(today.toEpochDay())

            following.copy(id = nextId)
        }

        if (closed != null) surfaces.refresh()
        return closed
    }

    /**
     * The day a period being closed now should be recorded as ending on.
     *
     * Closing early shortens the period to today rather than leaving the rest
     * of it hanging, because the next one starts the day after this one ends
     * and periods are contiguous. Closing late leaves the end where it was —
     * the days of overrun already belong to a period that was still open.
     */
    private fun closingEndDay(period: Period, today: LocalDate = LocalDate.now()): Long =
        minOf(period.endEpochDay, today.toEpochDay()).coerceAtLeast(period.startEpochDay)

    /**
     * How many calendar days of the period had ease-off switched on.
     *
     * Counted as days touched rather than as hours divided by 24: two hours
     * either side of midnight is two days you were easing off, and nobody
     * thinks of it as 0.08 of one.
     */
    private suspend fun easedOffDays(fromMs: Long, toMs: Long): Int {
        val spans: List<LowCapacitySpan> = lowCapacityDao.spansOverlapping(fromMs, toMs)
        if (spans.isEmpty()) return 0
        val days = sortedSetOf<Long>()
        spans.forEach { span ->
            var day = dayOf(maxOf(span.startedAtMs, fromMs))
            val last = dayOf(minOf(span.endedAtMs ?: toMs, toMs))
            while (day <= last) {
                days.add(day)
                day++
            }
        }
        return days.size
    }

    private fun startOfDayMs(date: LocalDate): Long =
        date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun dayOf(ms: Long): Long =
        Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
}
