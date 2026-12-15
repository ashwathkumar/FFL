package com.ashwath.ffl.notifications

import com.ashwath.ffl.data.db.AssignmentDao
import com.ashwath.ffl.data.db.LowCapacityDao
import com.ashwath.ffl.data.db.PeriodDao
import com.ashwath.ffl.data.db.TaskDao
import com.ashwath.ffl.data.model.Tier
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

data class Digest(val title: String, val body: String)

private val DayName: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE")

@Singleton
class DigestBuilder @Inject constructor(
    private val taskDao: TaskDao,
    private val periodDao: PeriodDao,
    private val assignmentDao: AssignmentDao,
    private val lowCapacityDao: LowCapacityDao
) {

    suspend fun build(today: LocalDate = LocalDate.now()): Digest {
        val count = taskDao.countDueBy(today.toEpochDay())
        val period = periodDao.getOpen()
        val board = period?.let { assignmentDao.getBoardForPeriod(it.id) }.orEmpty()
        val easing = lowCapacityDao.getOpen() != null

        val focus = board.filter { it.tier == Tier.FOCUS }.map { it.area.name }
        val floor = board.filter { it.tier == Tier.FLOOR }.map { it.area.name }

        val parts = buildList {
            add(
                when (count) {
                    0 -> "Nothing scheduled"
                    1 -> "1 task"
                    else -> count.toString() + " tasks"
                }
            )
            // Easing off reaches the digest too: Floor only, and no Focus to
            // measure the day against.
            if (!easing && focus.isNotEmpty()) add("Focus: " + focus.joinToString(", "))
            if (floor.isNotEmpty()) add("Floor: " + floor.joinToString(", "))
        }

        return Digest(
            title = if (easing) today.format(DayName) + " · easing off" else today.format(DayName),
            body = parts.joinToString(" · ")
        )
    }
}
