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

    companion object {
        /** The calendar quarter containing [today], used to seed a first run. */
        fun quarterOf(today: LocalDate): Period {
            val firstMonthOfQuarter = ((today.monthValue - 1) / 3) * 3 + 1
            val start = LocalDate.of(today.year, firstMonthOfQuarter, 1)
            val end = start.plusMonths(3).minusDays(1)
            val quarterNumber = (firstMonthOfQuarter - 1) / 3 + 1
            return Period(
                label = "Q" + quarterNumber + " " + today.year,
                startEpochDay = start.toEpochDay(),
                endEpochDay = end.toEpochDay()
            )
        }
    }
}
