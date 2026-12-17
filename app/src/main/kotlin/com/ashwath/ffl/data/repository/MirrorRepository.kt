package com.ashwath.ffl.data.repository

import com.ashwath.ffl.data.db.AssignmentDao
import com.ashwath.ffl.data.db.LowCapacityDao
import com.ashwath.ffl.data.db.PeriodDao
import com.ashwath.ffl.data.db.TaskDao
import com.ashwath.ffl.data.db.TaskListDao
import com.ashwath.ffl.data.model.AreaHistory
import com.ashwath.ffl.data.model.Density
import com.ashwath.ffl.data.model.DoneStamp
import com.ashwath.ffl.data.model.ListHistory
import com.ashwath.ffl.data.model.LowCapacitySpan
import com.ashwath.ffl.data.model.Mirror
import com.ashwath.ffl.data.model.Tier
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The board in the past tense.
 *
 * Reads only. Nothing here writes, which is most of why it can be trusted:
 * the mirror cannot quietly decide something on your behalf, and leaving it
 * costs nothing.
 */
@Singleton
class MirrorRepository @Inject constructor(
    private val periodDao: PeriodDao,
    private val assignmentDao: AssignmentDao,
    private val taskDao: TaskDao,
    private val listDao: TaskListDao,
    private val lowCapacityDao: LowCapacityDao
) {

    suspend fun mirrorOfOpenPeriod(
        now: Long = System.currentTimeMillis(),
        today: LocalDate = LocalDate.now()
    ): Mirror? {
        val period = periodDao.getOpen() ?: return null

        val start = period.startDate
        val from = startOfDayMs(start)
        // A period can be set to start tomorrow, and until it does there is
        // nothing to mirror. Clamping rather than going negative keeps the
        // screen saying "starts on the 21st" instead of inventing a week.
        val to = maxOf(now, from)

        // Days the period has actually run, today included. Weeks are counted
        // from its start day rather than from Monday: this is the sixth week
        // of the period, not the fiftieth of the year.
        val daysElapsed = if (now < from) 0L else today.toEpochDay() - start.toEpochDay() + 1
        val weeksElapsed = ((daysElapsed + 6L) / 7L).toInt().coerceAtLeast(0)

        val stamps = if (to > from) taskDao.doneStampsBetween(from, to) else emptyList()
        val byArea = stamps.groupBy { it.areaId }
        val byList = stamps.filter { it.listId != null }.groupBy { it.listId }

        val board = assignmentDao.getBoardForPeriod(period.id)
        val areas = board
            .sortedWith(compareBy({ Tier.entries.indexOf(it.tier) }, { it.sortOrder }))
            .map { assignment ->
                val theirs = byArea[assignment.area.id].orEmpty()
                AreaHistory(
                    assignment = assignment,
                    doneCount = theirs.size,
                    lastDoneAtMs = theirs.maxOfOrNull { it.completedAtMs },
                    weeks = weeksOf(theirs, start, weeksElapsed)
                )
            }

        // Only the lists with something behind them. A list that has had
        // nothing finished in it is not a nought on this screen; it is simply
        // not on it.
        val lists = listDao.getAll().mapNotNull { list ->
            val theirs = byList[list.id].orEmpty()
            if (theirs.isEmpty()) null else ListHistory(
                list = list,
                doneCount = theirs.size,
                lastDoneAtMs = theirs.maxOfOrNull { it.completedAtMs }
            )
        }

        return Mirror(
            period = period,
            weeksElapsed = weeksElapsed,
            areas = areas,
            lists = lists,
            // Untagged means tagged with nothing at all: no area and no list.
            // A finished list item with no area is already named above under
            // the list it came out of, and "another 2 things" has to mean
            // another.
            untaggedDone = stamps.count { it.areaId == null && it.listId == null },
            easedOffDays = easedOffDays(from, to)
        )
    }

    /**
     * One entry per week the period has run, oldest first.
     *
     * Bucketed against the calendar rather than by dividing milliseconds, so
     * the week containing a clock change is still seven days long.
     */
    private fun weeksOf(stamps: List<DoneStamp>, start: LocalDate, weeks: Int): List<Density> {
        if (weeks <= 0) return emptyList()
        val counts = IntArray(weeks)
        stamps.forEach { stamp ->
            val day = dayOf(stamp.completedAtMs) - start.toEpochDay()
            if (day < 0) return@forEach
            val week = (day / 7L).toInt()
            if (week in counts.indices) counts[week]++
        }
        return counts.map { Density.of(it) }
    }

    /**
     * How many calendar days of the period so far had ease-off switched on.
     *
     * The same count the review shows, and here for the same reason: it goes
     * near the top so it colours what follows, rather than leaving a quiet
     * stretch to be explained to yourself.
     */
    private suspend fun easedOffDays(fromMs: Long, toMs: Long): Int {
        if (toMs <= fromMs) return 0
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
