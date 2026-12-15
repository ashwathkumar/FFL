package com.ashwath.ffl.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * A durable part of life: Fitness, Writing, Family.
 *
 * Areas outlive periods. Their tier is not stored here — it is an [Assignment]
 * for one period, so the same area can be a Focus one quarter and Later the
 * next without losing its history.
 */
@Entity(tableName = "areas")
data class Area(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAtMs: Long = System.currentTimeMillis(),
    val archivedAtMs: Long? = null
)
