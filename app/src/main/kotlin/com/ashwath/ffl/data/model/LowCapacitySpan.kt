package com.ashwath.ffl.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * A stretch the user declared as low capacity.
 *
 * Declared, never detected — the app does not get to decide you are struggling.
 * Stored as spans rather than a flag so a period review can say "you called two
 * low weeks in here" instead of silently pretending the dip never happened.
 */
@Entity(tableName = "low_capacity_spans")
data class LowCapacitySpan(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAtMs: Long,
    val endedAtMs: Long? = null,
    val note: String? = null
)
