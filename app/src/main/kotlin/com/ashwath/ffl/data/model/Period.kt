package com.ashwath.ffl.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.LocalDate

/**
 * A stretch of time you sort your areas for — a quarter by default.
 *
 * Periods are contiguous and non-overlapping, and exactly one is open at a
 * time. [closedAtMs] marks the end of sorting and the start of the review.
 */
@Entity(tableName = "periods")
data class Period(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val startEpochDay: Long,
    val endEpochDay: Long,
    val closedAtMs: Long? = null,
    val reviewNotes: String? = null
) {
    val startDate: LocalDate get() = LocalDate.ofEpochDay(startEpochDay)
    val endDate: LocalDate get() = LocalDate.ofEpochDay(endEpochDay)

    /** Whether the last day of this period is behind [today]. */
    fun hasEnded(today: LocalDate = LocalDate.now()): Boolean =
        today.toEpochDay() > endEpochDay

    companion object {
        /**
         * The period that takes over when [previous] closes.
         *
         * It begins the day after [previous] ends, which is what keeps
         * periods contiguous when one is closed early — closing on 20
         * December shortens the old period to that day and the new one picks
         * up on the 21st rather than leaving ten days belonging to nothing.
         *
         * Its label and end come from the calendar quarter after the one the
         * closed period began in, never the one it is starting inside. Closing
         * Q4 early would otherwise hand back a second, ten-day "Q4 2026",
         * which is a name for the same stretch of time saying two things.
         */
        fun following(previous: Period): Period {
            val start = LocalDate.ofEpochDay(previous.endEpochDay + 1)
            val previousQuarter = quarterStartOf(previous.startDate)
            var quarter = quarterStartOf(start)
            if (!quarter.isAfter(previousQuarter)) quarter = previousQuarter.plusMonths(3)
            val end = quarter.plusMonths(3).minusDays(1)
            return Period(
                label = labelOf(quarter),
                startEpochDay = start.toEpochDay(),
                endEpochDay = maxOf(end.toEpochDay(), start.toEpochDay())
            )
        }

        private fun quarterStartOf(date: LocalDate): LocalDate =
            LocalDate.of(date.year, ((date.monthValue - 1) / 3) * 3 + 1, 1)

        private fun labelOf(quarterStart: LocalDate): String =
            "Q" + ((quarterStart.monthValue - 1) / 3 + 1) + " " + quarterStart.year

        /** The calendar quarter containing [today], used to seed a first run. */
        fun quarterOf(today: LocalDate): Period {
            val start = quarterStartOf(today)
            return Period(
                label = labelOf(start),
                startEpochDay = start.toEpochDay(),
                endEpochDay = start.plusMonths(3).minusDays(1).toEpochDay()
            )
        }
    }
}
