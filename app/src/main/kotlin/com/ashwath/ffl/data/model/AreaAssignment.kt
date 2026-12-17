package com.ashwath.ffl.data.model

import androidx.room.Embedded

/** An area joined to its placement in the period being shown. */
data class AreaAssignment(
    @Embedded val area: Area,
    val tier: Tier,
    val intention: String?,
    val sortOrder: Int
)

/**
 * What one area has to show for a period: things finished, and when the last
 * of them was.
 *
 * Both halves can only grow. There is no denominator here and there is not
 * going to be one — the review reports what happened, and a fraction is the
 * shape of a grade.
 */
data class AreaDoneTally(
    val areaId: Long?,
    val doneCount: Int,
    val lastDoneAtMs: Long?
)
