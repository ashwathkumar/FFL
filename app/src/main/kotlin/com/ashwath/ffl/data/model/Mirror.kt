package com.ashwath.ffl.data.model

/**
 * One finished thing, reduced to where it belonged and when it happened.
 *
 * Deliberately not aggregated in SQL. Bucketing by week has to agree with the
 * calendar a person lives in — a week that straddles a daylight saving change
 * is still seven days — and dividing milliseconds gets that wrong twice a
 * year. The volume over one period is small enough that doing it in Kotlin
 * costs nothing and is right.
 */
data class DoneStamp(
    val areaId: Long?,
    val listId: Long?,
    val completedAtMs: Long
)

/**
 * How much a week held, in the only grades this app recognises.
 *
 * Three steps at fixed counts, not a scale drawn from the busiest week. A
 * relative scale would quietly answer "compared to your best week?", which is
 * the question underneath every chart that makes people feel bad.
 */
enum class Density {
    NONE,
    SOME,
    MORE,
    MOST;

    companion object {
        fun of(count: Int): Density = when {
            count <= 0 -> NONE
            count <= 2 -> SOME
            count <= 5 -> MORE
            else -> MOST
        }
    }
}

/**
 * What the open period has to show for one area.
 *
 * [weeks] runs from the start of the period to the week in progress, and no
 * further. A strip stretched across weeks that have not happened yet would be
 * drawing the future as absence, which is the whole failure mode this screen
 * is built to avoid.
 */
data class AreaHistory(
    val assignment: AreaAssignment,
    val doneCount: Int,
    val lastDoneAtMs: Long?,
    val weeks: List<Density>
) {
    val area: Area get() = assignment.area
    val tier: Tier get() = assignment.tier
    val quiet: Boolean get() = doneCount == 0
}

/** The same, for a persistent list. Only ever shown when it has something. */
data class ListHistory(
    val list: TaskList,
    val doneCount: Int,
    val lastDoneAtMs: Long?
)

/**
 * The board in the past tense.
 *
 * Every number on it can only go up, and none of them has a denominator.
 * [weeksElapsed] is a position in the period, never a proportion of it: "week
 * 6" is where you are, "6 of 15" is a progress bar wearing a sentence.
 */
data class Mirror(
    val period: Period,
    /** Weeks of the period that have begun. Zero before it starts. */
    val weeksElapsed: Int,
    val areas: List<AreaHistory>,
    val lists: List<ListHistory>,
    val untaggedDone: Int,
    val easedOffDays: Int
) {
    val started: Boolean get() = weeksElapsed > 0
    val anythingDone: Boolean
        get() = untaggedDone > 0 || areas.any { !it.quiet } || lists.isNotEmpty()

    /** Strips only earn their space once there is a shape to see. */
    val showStrips: Boolean get() = weeksElapsed >= 3
}
