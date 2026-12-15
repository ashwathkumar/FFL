package com.ashwath.ffl.data.model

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
    indices = [Index("areaId"), Index("dueEpochDay")]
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
    val sortOrder: Int = 0
) {
    val isDone: Boolean get() = completedAtMs != null
}

/**
 * A task joined to the area it is tagged with, and to where that area sits in
 * the period being shown — so a task can wear its tier's colour.
 *
 * [areaTier] stays a String rather than a [Tier]: the column is nullable for
 * untagged tasks, and a nullable converter would collide with the non-null one
 * [Assignment] needs.
 */
data class TaskWithArea(
    @Embedded val task: Task,
    val areaName: String?,
    val areaTier: String?
) {
    val tier: Tier?
        get() = areaTier?.let { runCatching { Tier.valueOf(it) }.getOrNull() }
}
