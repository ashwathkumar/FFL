package com.ashwath.ffl.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.LocalDate
import java.time.format.DateTimeFormatter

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

    /**
     * Whether this period is exactly a calendar quarter.
     *
     * Decides what shape its successor is proposed in. A period someone
     * dated by hand is a rhythm they chose, and the next one should match it
     * rather than snapping back to the calendar.
     */
    val isCalendarQuarter: Boolean
        get() {
            val quarter = LocalDate.of(
                startDate.year, ((startDate.monthValue - 1) / 3) * 3 + 1, 1
            )
            return startDate == quarter && endDate == quarter.plusMonths(3).minusDays(1)
        }

    /** Whether the last day of this period is behind [today]. */
    fun hasEnded(today: LocalDate = LocalDate.now()): Boolean =
        today.toEpochDay() > endEpochDay

    companion object {
        /**
         * A proposal for the period that takes over when [previous] closes.
         *
         * A proposal, not a decision: the review puts this in front of you
         * with its name and both dates editable, because a quarter is only
         * this app's default and never its unit. Nothing here is written
         * until the close goes through.
         *
         * It begins on [startingOn], the day after [previous] ends unless
         * told otherwise. A close that lands early shortens the old period
         * and passes the shortened day here, which is what keeps periods
         * contiguous: closing on 20 December hands the 21st to the new one
         * rather than leaving ten days belonging to nothing.
         *
         * How long it runs depends on what it is following. A calendar
         * quarter is followed by the next calendar quarter. Anything else is
         * followed by a period of its own length: a six-week block proposes
         * another six weeks, because the rhythm someone chose is better
         * evidence of what they want next than the calendar is.
         *
         * That length is the one [previous] was *planned* at, not the one it
         * was cut to. Abandoning a six-week block after four days means the
         * next six weeks, not the next four days — otherwise a single early
         * close would quietly collapse the rhythm it was meant to keep.
         */
        fun following(previous: Period, startingOn: Long = previous.endEpochDay + 1): Period {
            val start = LocalDate.ofEpochDay(startingOn)
            return if (previous.isCalendarQuarter) {
                // The quarter after the one the closed period *began* in,
                // never the one the new period happens to start inside.
                // Closing Q4 early would otherwise hand back a second,
                // ten-day "Q4 2026" — one name for two stretches of time.
                val quarter = quarterStartOf(previous.startDate).plusMonths(3)
                Period(
                    label = labelOf(quarter),
                    startEpochDay = start.toEpochDay(),
                    endEpochDay = maxOf(
                        quarter.plusMonths(3).minusDays(1).toEpochDay(),
                        start.toEpochDay()
                    )
                )
            } else {
                val end = start.plusDays(previous.endEpochDay - previous.startEpochDay)
                Period(
                    label = nextLabel(previous.label, start, end),
                    startEpochDay = start.toEpochDay(),
                    endEpochDay = end.toEpochDay()
                )
            }
        }

        /**
         * What to call the period after one with a name of its own.
         *
         * A trailing number is counted on, so "Sprint 1" proposes "Sprint 2"
         * and nobody has to retype it. With nothing to count on, the dates
         * are the honest answer — a name is easier to replace than to
         * invent, and "Marathon block" twice over would be a lie.
         *
         * Only when the name holds exactly one number. "Q1 2027" with dates
         * of its own holds two, and there is no telling which one is the
         * counter: guessing produces "Q1 2028" when "Q2 2027" was meant.
         * The dates are the better answer than a confident wrong name.
         */
        private fun nextLabel(previous: String, start: LocalDate, end: LocalDate): String {
            val clean = previous.trim()
            val numbers = Regex("""\d+""").findAll(clean).toList()
            if (numbers.size == 1) {
                val only = numbers.single()
                // And only at the end, where a counter lives. The 4 of
                // "Q4 planning" is not one.
                if (only.range.last == clean.lastIndex) {
                    only.value.toIntOrNull()?.let {
                        return clean.take(only.range.first) + (it + 1)
                    }
                }
            }
            return start.format(ShortDate) + " – " + end.format(ShortDate)
        }

        private val ShortDate: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM")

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
