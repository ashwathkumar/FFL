package com.ashwath.ffl.data.model

import androidx.room.Embedded

/** An area joined to its placement in the period being shown. */
data class AreaAssignment(
    @Embedded val area: Area,
    val tier: Tier,
    val intention: String?,
    val sortOrder: Int
)
