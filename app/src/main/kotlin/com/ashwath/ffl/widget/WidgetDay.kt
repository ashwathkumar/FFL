package com.ashwath.ffl.widget

import android.content.Context
import com.ashwath.ffl.data.model.AreaAssignment
import com.ashwath.ffl.data.model.TaskWithArea
import com.ashwath.ffl.data.model.Tier
import com.ashwath.ffl.data.model.shapeOfDay
import com.ashwath.ffl.ui.today.minuteOfDay
import com.ashwath.ffl.ui.today.windowLabel
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private val DayLabel: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM")

/**
 * How often the widget re-reads the clock.
 *
 * Coarser than the screen's half-minute: all it decides here is which rows are
 * dimmed. A plain delay never wakes the device, so this costs nothing while the
 * phone is asleep — the periodic update in the widget's info file covers that.
 */
private const val TICK_MS = 5 * 60 * 1000L

internal data class WidgetTask(
    val id: Long,
    val title: String,
    val meta: String?,
    val tier: Tier?,
    /** True once the day has reached it. Dims the ones still ahead. */
    val reached: Boolean
)

internal data class WidgetDay(
    val date: String = "",
    val focus: List<String> = emptyList(),
    val easing: Boolean = false,
    val tasks: List<WidgetTask> = emptyList(),
    /** Today's repeats, which the list leaves to one line at the foot. */
    val repeating: Int = 0
)

/**
 * The day as the home screen sees it, kept current.
 *
 * A widget that samples the database once is a widget that lies the moment you
 * tick something off: Glance keeps the composition alive and recomposes it, so
 * a snapshot taken outside it never changes. Watching the same flows the screen
 * watches makes the widget redraw itself.
 */
internal fun widgetDayFlow(context: Context): Flow<WidgetDay> {
    val entry = entryPoint(context)
    val clock = flow {
        while (true) {
            emit(LocalTime.now())
            delay(TICK_MS)
        }
    }
    return combine(
        entry.taskRepository().openTasks,
        entry.planRepository().openBoard,
        entry.capacityRepository().openSpan,
        clock
    ) { open, board, span, now -> buildDay(open, board, span != null, now) }
}

/** The first draw, and the one chance to notice a day that has no rows yet. */
internal suspend fun loadWidgetDay(context: Context): WidgetDay {
    val entry = entryPoint(context)
    // The home screen may be the first thing to ask about today.
    runCatching { entry.seriesMaterialiser().fill() }
    return buildDay(
        open = entry.taskRepository().openTasks.first(),
        board = entry.planRepository().openBoard.first(),
        easing = entry.capacityRepository().openSpan.first() != null,
        now = LocalTime.now()
    )
}

/**
 * The split between now and later comes from the same `shapeOfDay` the screen
 * uses, so the two can never disagree about what today holds — but the widget
 * renders one list, because a heading costs more than it earns at this size.
 *
 * Repeats come out of that list and are left to a single line at the foot.
 * Sinking them was the first attempt and it was not enough: six routines still
 * occupy six rows, and on a four-row widget they are simply the whole thing
 * pushed off the bottom. What the home screen is for is the handful of things
 * that are only true today.
 *
 * That line carries a number, which is the one place this app allows itself
 * one. It is not a score: it cannot be behind, it counts what is there rather
 * than what is missing, and it exists so you can tell whether tapping is worth
 * it. A day with no repeats shows no line at all, rather than a zero.
 *
 * Among what is left, a window that has closed sinks, and what you said does
 * not count sinks below that. Anchored-first is right in the morning and wrong
 * by lunchtime: a 6am task held the top of the widget until midnight, which is
 * the one position on the home screen worth anything.
 */
private fun buildDay(
    open: List<TaskWithArea>,
    board: List<AreaAssignment>,
    easing: Boolean,
    now: LocalTime
): WidgetDay {
    val today = LocalDate.now()
    val minute = minuteOfDay(now)
    val shape = shapeOfDay(open, today.toEpochDay(), minute)

    val rows = shape.now.map { it to rankOf(it, minute) } +
        shape.later.map { it to AHEAD }
    val (repeating, once) = rows.partition { it.first.task.repeats }

    return WidgetDay(
        date = today.format(DayLabel),
        // Easing off reaches the home screen too: no Focus to measure the day
        // against while you have said you are running low.
        focus = if (easing) emptyList() else board.filter { it.tier == Tier.FOCUS }
            .map { it.area.name },
        easing = easing,
        tasks = once
            // Stable, so the time order `shapeOfDay` already put these in
            // survives inside each band.
            .sortedWith(
                compareBy<Pair<TaskWithArea, Int>> {
                    if (it.first.task.countsTowardDay) 0 else 1
                }.thenBy { it.second }
            )
            .map { (item, rank) ->
                WidgetTask(
                    id = item.task.id,
                    title = item.task.title,
                    meta = listOfNotNull(
                        windowLabel(item.task.startMinuteOfDay, item.task.endMinuteOfDay),
                        item.listName,
                        item.areaName
                    ).joinToString(" · ").ifBlank { null },
                    tier = item.tier,
                    reached = rank <= UNTIMED
                )
            },
        repeating = repeating.size
    )
}

private const val ANCHORED = 0
private const val UNTIMED = 1
private const val AHEAD = 2
private const val BEHIND = 3

/**
 * Where a row sits within its half of the list.
 *
 * Live things first, in the order the day asks for them; then what you can do
 * at any point today; then what the day has not reached; then what it has gone
 * past. The last two are the dimmed ones — "not now", whether that is not yet
 * or no longer.
 */
private fun rankOf(item: TaskWithArea, minute: Int): Int {
    val end = item.task.endMinuteOfDay
    return when {
        end != null && minute >= end -> BEHIND
        item.task.startMinuteOfDay != null -> ANCHORED
        else -> UNTIMED
    }
}

private fun entryPoint(context: Context): WidgetEntryPoint =
    EntryPointAccessors.fromApplication(
        context.applicationContext, WidgetEntryPoint::class.java
    )
