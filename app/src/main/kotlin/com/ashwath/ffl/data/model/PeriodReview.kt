package com.ashwath.ffl.data.model

/**
 * One area, and what the period has to show for it.
 *
 * [doneCount] and [lastDoneAtMs] can only ever grow. There is no denominator
 * here and there is not going to be one: a fraction is the shape of a grade,
 * and this screen reports.
 *
 * [quiet] is as close as the app comes to saying nothing happened, and it is
 * never rendered as a zero. It exists so a Focus area with nothing behind it
 * can be asked the one question worth asking — whether it is still a Focus —
 * instead of being told off.
 */
data class AreaReview(
    val assignment: AreaAssignment,
    val doneCount: Int,
    val lastDoneAtMs: Long?
) {
    val area: Area get() = assignment.area
    val tier: Tier get() = assignment.tier
    val quiet: Boolean get() = doneCount == 0
}

/**
 * Everything the app can honestly say about a period that is ending, and the
 * period waiting to take over.
 *
 * [next] is a proposal, not a row: nothing is written until the close goes
 * through, so backing out of the review leaves no trace.
 */
data class PeriodReview(
    val period: Period,
    val areas: List<AreaReview>,
    /** Finished things that were never tagged to an area. */
    val untaggedDone: Int,
    /** Calendar days inside the period on which ease-off was on. */
    val easedOffDays: Int,
    val next: Period
) {
    val anythingDone: Boolean
        get() = untaggedDone > 0 || areas.any { !it.quiet }
}
