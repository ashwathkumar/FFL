package com.ashwath.ffl.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

/** Where one area sits on the attention axis for one period. */
@Entity(
    tableName = "assignments",
    primaryKeys = ["periodId", "areaId"],
    foreignKeys = [
        ForeignKey(
            entity = Period::class,
            parentColumns = ["id"],
            childColumns = ["periodId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = Area::class,
            parentColumns = ["id"],
            childColumns = ["areaId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("areaId"), Index("periodId")]
)
data class Assignment(
    val periodId: Long,
    val areaId: Long,
    val tier: Tier,
    /** One line on what you actually mean by it this period. Optional. */
    val intention: String? = null,
    val sortOrder: Int = 0
)
