package com.ashwath.ffl.data.model

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One thing to do.
 *
 * [dueEpochDay] is nullable on purpose. Forcing a date on everything invents
 * deadlines nobody chose, and an invented deadline is just a scold waiting to
 * happen — undated work lives under Anytime instead.
 *
 * [areaId] is optional too. Mandatory classification turns the app into data
 * entry; the areas earn their keep by colouring what you did, not by gatekeeping
 * what you can write down.
 *
 * [seriesId] marks this row as one day of a repeat. There is no foreign key to
 * `task_series` on purpose: SQLite cannot add a constraint to a table after the
 * fact, and recreating `tasks` for it would buy nothing a short delete in
 * `TaskRepository` does not already do.
 */
@Entity(
    tableName = "tasks",
    foreignKeys = [
        ForeignKey(
            entity = Area::class,
            parentColumns = ["id"],
            childColumns = ["areaId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index("areaId"), Index("dueEpochDay"), Index("seriesId"), Index("listId")
    ]
)
data class Task(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val notes: String? = null,
    val areaId: Long? = null,
    val dueEpochDay: Long? = null,
    /** When to be nudged about it. Independent of [dueEpochDay]. */
    val remindAtMs: Long? = null,
    val completedAtMs: Long? = null,
    val createdAtMs: Long = System.currentTimeMillis(),
    val sortOrder: Int = 0,
    /** The repeat this day belongs to, if it is one. */
    val seriesId: Long? = null,
    /** Minute of day the window opens. Null means the task has no time. */
    val startMinuteOfDay: Int? = null,
    /** Minute of day it closes. Null with a start means the rest of the day. */
    val endMinuteOfDay: Int? = null,
    /**
     * Whether this is part of how much the day holds.
     *
     * Brushing your teeth at night is a real thing you do and belongs in the
     * day, but counting it would inflate every digest with the baseline you
     * keep anyway. Off, it still shows up; it just stops being a number.
     */
    @ColumnInfo(defaultValue = "1")
    val countsTowardDay: Boolean = true,
    /** The persistent list this belongs to, if it came from one. */
    val listId: Long? = null,
    /**
     * With no date, whether this belongs in Anytime.
     *
     * It only means anything for an undated task, and it is the whole
     * difference between the two kinds of those. A loose one is always true —
     * Anytime is where it lives, and a false here would leave it visible
     * nowhere at all. One written inside a list starts false, which is the
     * point of a list: somewhere to put forty things without forty things
     * arriving in the bucket you keep for what you might pick up today.
     *
     * Saying "Anytime" to a list task sets it true, and then it is in both.
     */
    @ColumnInfo(defaultValue = "1")
    val anytime: Boolean = true
) {
    val isDone: Boolean get() = completedAtMs != null

    val repeats: Boolean get() = seriesId != null

    val inList: Boolean get() = listId != null

    /** Whether this turns up anywhere other than the list it belongs to. */
    val showsOutsideItsList: Boolean get() = dueEpochDay != null || anytime
}

/**
 * A task joined to the area it is tagged with, to where that area sits in the
 * period being shown — so a task can wear its tier's colour — and to the repeat
 * it came from, so opening one shows the rule that made it.
 *
 * [areaTier] stays a String rather than a [Tier]: the column is nullable for
 * untagged tasks, and a nullable converter would collide with the non-null one
 * [Assignment] needs. [seriesRule] is a String for the same reason.
 */
data class TaskWithArea(
    @Embedded val task: Task,
    val areaName: String?,
    val areaTier: String?,
    val seriesRule: String? = null,
    val seriesWeekdays: Int? = null,
    val seriesDayOfMonth: Int? = null,
    /** The list it came from, so a dated one can say where it belongs. */
    val listName: String? = null,
    val listColorArgb: Int? = null
) {
    val tier: Tier?
        get() = areaTier?.let { runCatching { Tier.valueOf(it) }.getOrNull() }

    val repeat: RepeatSpec?
        get() = seriesRule
            ?.let { runCatching { RepeatRule.valueOf(it) }.getOrNull() }
            ?.let { RepeatSpec(it, seriesWeekdays ?: 0, seriesDayOfMonth ?: 1) }
}

/**
 * What the editor hands back. One object rather than nine positional arguments
 * threaded through the screen, the ViewModel and the repository.
 */
data class TaskDraft(
    val title: String,
    val notes: String? = null,
    val areaId: Long? = null,
    val dueEpochDay: Long? = null,
    val remindAtMs: Long? = null,
    val startMinuteOfDay: Int? = null,
    val endMinuteOfDay: Int? = null,
    val repeat: RepeatSpec? = null,
    /** For a repeat: ring at the window's start, every time it comes round. */
    val remindAtStart: Boolean = false,
    /** Minutes before the start to ring. 0 is on time. */
    val remindLeadMinutes: Int = 0,
    val countsTowardDay: Boolean = true,
    val listId: Long? = null,
    /**
     * Whether an undated task belongs in Anytime.
     *
     * Forced true for anything with no list, since the alternative is a task
     * that exists on no screen. The editor only offers the choice where it is
     * a real one.
     */
    val anytime: Boolean = true
)
