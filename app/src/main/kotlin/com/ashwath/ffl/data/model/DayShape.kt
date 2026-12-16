package com.ashwath.ffl.data.model

/**
 * What a day holds, once the clock has had its say.
 *
 * [now] is what the day is asking for already; [later] is what it will ask for
 * once a window opens. Both are in time order, anchored things first.
 */
data class DayShape(
    val now: List<TaskWithArea> = emptyList(),
    val later: List<TaskWithArea> = emptyList()
) {
    /** The whole day in one list, for surfaces too small to split it. */
    val all: List<TaskWithArea> get() = now + later

    val isEmpty: Boolean get() = now.isEmpty() && later.isEmpty()
}

/**
 * Sorts what is dated for today or earlier into what the day holds now and what
 * it holds later on.
 *
 * It lives here rather than in a ViewModel because the widget has to reach the
 * same answer as the screen; a home screen that disagrees with the app about
 * what today holds is worse than no home screen at all.
 *
 * Two rules do the work, and both are about not nagging:
 *
 * A repeat's missed day does not follow you around. Yesterday's 8:30 meditation
 * is gone — today's is the one that counts, and two rows saying the same thing
 * would only be a tally of what you did not do.
 *
 * A window that has closed takes its task with it, but only when another day of
 * it is coming. A one-off has no tomorrow to roll into, so it stays in the day
 * rather than quietly disappearing.
 */
fun shapeOfDay(open: List<TaskWithArea>, today: Long, minute: Int): DayShape {
    val now = mutableListOf<TaskWithArea>()
    val later = mutableListOf<TaskWithArea>()
    for (item in open) {
        val due = item.task.dueEpochDay ?: continue
        if (due > today) continue
        val repeats = item.task.repeats
        // The query already drops these; this is the exact midnight boundary,
        // for the half-minute before the coarser date check downstream of it
        // has noticed that the day turned over.
        if (due < today && repeats) continue
        val start = item.task.startMinuteOfDay
        val end = item.task.endMinuteOfDay
        when {
            start == null || due < today -> now += item
            minute < start -> later += item
            end != null && minute >= end -> if (!repeats) now += item
            else -> now += item
        }
    }
    // Anchored things first, in the order they happen; everything untimed
    // floats underneath.
    val byTime = compareBy<TaskWithArea> { it.task.startMinuteOfDay ?: Int.MAX_VALUE }
    return DayShape(now.sortedWith(byTime), later.sortedWith(byTime))
}
