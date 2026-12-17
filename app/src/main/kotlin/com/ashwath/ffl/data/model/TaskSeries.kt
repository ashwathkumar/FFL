package com.ashwath.ffl.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate

/**
 * How often a series comes round.
 *
 * Deliberately small. Full iCalendar recurrence buys edge cases nobody asked
 * for; these three cover what a person actually repeats.
 */
enum class RepeatRule { DAILY, WEEKLY, MONTHLY }

/**
 * The repeat an editor hands back, before it has a series row of its own.
 *
 * [weekdays] is a bitmask with Monday at bit 0, read only for [RepeatRule.WEEKLY].
 * [dayOfMonth] is read only for [RepeatRule.MONTHLY].
 */
data class RepeatSpec(
    val rule: RepeatRule,
    val weekdays: Int = 0,
    val dayOfMonth: Int = 1
)

/**
 * A repeating task, stored as the rule rather than as a thousand rows.
 *
 * The occurrences themselves are real [Task] rows, written a few days at a time
 * by `SeriesMaterialiser`. A rule evaluated on the fly would have nowhere to
 * keep what you did on a given day, and the day you did it is the whole point
 * of a history worth looking back at.
 *
 * [filledThroughEpochDay] is the last day occurrences have been written for.
 * Nothing is ever backfilled: a day that has gone by cannot be done.
 */
@Entity(
    tableName = "task_series",
    foreignKeys = [
        ForeignKey(
            entity = Area::class,
            parentColumns = ["id"],
            childColumns = ["areaId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("areaId")]
)
data class TaskSeries(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val notes: String? = null,
    val areaId: Long? = null,
    val rule: RepeatRule,
    /** Bit per weekday, Monday at bit 0. Read for [RepeatRule.WEEKLY]. */
    val weekdays: Int = 0,
    /** Read for [RepeatRule.MONTHLY]. Clamped on short months. */
    val dayOfMonth: Int = 1,
    val startEpochDay: Long,
    /** The last day the series produces anything. Null runs on. */
    val endEpochDay: Long? = null,
    /** Minute of day the window opens. Null means the task has no time. */
    val startMinuteOfDay: Int? = null,
    /** Minute of day it closes. Null with a start means the rest of the day. */
    val endMinuteOfDay: Int? = null,
    val remindAtStart: Boolean = false,
    /**
     * How long before the window opens it should ring. 0 is on time.
     *
     * Minutes rather than an instant, because a repeat has no single one:
     * "half an hour before" has to mean half an hour before each occurrence,
     * and the materialiser works it out per day.
     */
    @ColumnInfo(defaultValue = "0")
    val remindLeadMinutes: Int = 0,
    @ColumnInfo(defaultValue = "1")
    val countsTowardDay: Boolean = true,
    val filledThroughEpochDay: Long,
    val createdAtMs: Long = System.currentTimeMillis()
) {
    fun occursOn(date: LocalDate): Boolean {
        val day = date.toEpochDay()
        if (day < startEpochDay) return false
        if (endEpochDay != null && day > endEpochDay) return false
        return when (rule) {
            RepeatRule.DAILY -> true
            RepeatRule.WEEKLY -> weekdays and weekdayBit(date) != 0
            // The 31st of a 30-day month lands on the 30th rather than
            // skipping the month altogether.
            RepeatRule.MONTHLY -> date.dayOfMonth == minOf(dayOfMonth, date.lengthOfMonth())
        }
    }

    companion object {
        fun weekdayBit(date: LocalDate): Int = 1 shl (date.dayOfWeek.value - 1)
    }
}
