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
    val tasks: List<WidgetTask> = emptyList()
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
 * What the day has not reached yet is dimmed instead.
 */
private fun buildDay(
    open: List<TaskWithArea>,
    board: List<AreaAssignment>,
    easing: Boolean,
    now: LocalTime
): WidgetDay {
    val today = LocalDate.now()
    val shape = shapeOfDay(open, today.toEpochDay(), minuteOfDay(now))
    fun render(reached: Boolean): (TaskWithArea) -> WidgetTask = { item ->
        WidgetTask(
            id = item.task.id,
            title = item.task.title,
            meta = listOfNotNull(
                windowLabel(item.task.startMinuteOfDay, item.task.endMinuteOfDay),
                item.areaName
            ).joinToString(" \u00b7 ").ifBlank { null },
            tier = item.tier,
            reached = reached
        )
    }
    return WidgetDay(
        date = today.format(DayLabel),
        // Easing off reaches the home screen too: no Focus to measure the day
        // against while you have said you are running low.
        focus = if (easing) emptyList() else board.filter { it.tier == Tier.FOCUS }
            .map { it.area.name },
        easing = easing,
        tasks = shape.now.map(render(true)) + shape.later.map(render(false))
    )
}

private fun entryPoint(context: Context): WidgetEntryPoint =
    EntryPointAccessors.fromApplication(
        context.applicationContext, WidgetEntryPoint::class.java
    )
