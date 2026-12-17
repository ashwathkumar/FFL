package com.ashwath.ffl.data.model

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * A named body of work that outlives any one day: Kitchen, Books to read,
 * Someday.
 *
 * The point of it is what it does *not* do. A list holds things you mean to
 * get to without them turning up anywhere else — not in Today, not in
 * Anytime, not in the digest's count. Anytime is for the handful of loose
 * things you would genuinely pick up given a free hour; forty items from a
 * renovation project would drown it, and a drowned list is one you stop
 * reading.
 *
 * A task leaves the list's gravity only when you give it a date, or say
 * outright that it belongs in Anytime. Both are deliberate acts.
 *
 * Empty lists are fine and are not prompted about. A list you have cleared
 * is a list that worked.
 */
@Entity(tableName = "task_lists")
data class TaskList(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val sortOrder: Int = 0,
    /**
     * A colour of your choosing, or none.
     *
     * Stored as the one colour you picked rather than a light and a dark
     * shade, with the two renderings derived from it, so a pale yellow
     * chosen in daylight still reads on the dark theme instead of
     * disappearing into the page.
     *
     * It lands on the chip and nowhere else. Red here must not be able to
     * make something look like a delete button, and amber must not be able
     * to pass for Focus.
     */
    val colorArgb: Int? = null,
    val createdAtMs: Long = System.currentTimeMillis()
)

/**
 * A list and how much is still in it.
 *
 * Only what is open, and only when there is some: a list showing "0" would
 * be absence rendered as a number, which is the one thing this app does not
 * do. An empty list shows its name and nothing else.
 */
data class TaskListSummary(
    @Embedded val list: TaskList,
    val openCount: Int
)
