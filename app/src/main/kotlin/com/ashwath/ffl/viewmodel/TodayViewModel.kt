package com.ashwath.ffl.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ashwath.ffl.data.model.AreaAssignment
import com.ashwath.ffl.data.model.TaskDraft
import com.ashwath.ffl.data.model.TaskWithArea
import com.ashwath.ffl.data.model.Tier
import com.ashwath.ffl.data.repository.CapacityRepository
import com.ashwath.ffl.data.repository.PlanRepository
import com.ashwath.ffl.data.repository.TaskRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject

data class TodayUiState(
    val today: List<TaskWithArea> = emptyList(),
    val laterToday: List<TaskWithArea> = emptyList(),
    val upcoming: List<TaskWithArea> = emptyList(),
    val anytime: List<TaskWithArea> = emptyList(),
    val doneToday: List<TaskWithArea> = emptyList(),
    val focusAreas: List<String> = emptyList(),
    val boardAreas: List<AreaAssignment> = emptyList(),
    val lowCapacity: Boolean = false,
    val loading: Boolean = true
) {
    val hasNothingOpen: Boolean
        get() = today.isEmpty() && laterToday.isEmpty() &&
            upcoming.isEmpty() && anytime.isEmpty()
}

/** How often the screen re-reads the clock, so a window opens on time. */
private const val TICK_MS = 30_000L

@HiltViewModel
class TodayViewModel @Inject constructor(
    private val taskRepository: TaskRepository,
    private val planRepository: PlanRepository,
    capacityRepository: CapacityRepository
) : ViewModel() {

    private val startOfToday: Long =
        LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    /**
     * Which bucket a windowed task belongs in turns on the time of day, so the
     * day has to be recomputed as the clock moves rather than only when the
     * data changes.
     */
    private val clock: Flow<LocalTime> = flow {
        while (true) {
            emit(LocalTime.now())
            delay(TICK_MS)
        }
    }

    val uiState: StateFlow<TodayUiState> = combine(
        taskRepository.openTasks,
        taskRepository.doneSince(startOfToday),
        planRepository.openBoard,
        capacityRepository.openSpan,
        clock
    ) { open, done, board, span, now ->
        val day = LocalDate.now().toEpochDay()
        val minute = now.hour * 60 + now.minute
        val split = splitDay(open, day, minute)
        TodayUiState(
            today = split.now,
            laterToday = split.later,
            upcoming = upcomingFrom(open, day),
            anytime = open.filter { it.task.dueEpochDay == null },
            doneToday = done,
            focusAreas = board.filter { it.tier == Tier.FOCUS }.map { it.area.name },
            boardAreas = board,
            lowCapacity = span != null,
            loading = false
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodayUiState())

    init {
        viewModelScope.launch {
            planRepository.ensureOpenPeriod()
            taskRepository.fillSeries()
        }
        // An app left open overnight should wake up to the new day's repeats.
        viewModelScope.launch {
            var day = LocalDate.now().toEpochDay()
            clock.collect {
                val today = LocalDate.now().toEpochDay()
                if (today != day) {
                    day = today
                    taskRepository.fillSeries()
                }
            }
        }
    }

    fun add(draft: TaskDraft) {
        if (draft.title.isBlank()) return
        viewModelScope.launch { taskRepository.add(draft) }
    }

    fun update(id: Long, draft: TaskDraft) {
        if (draft.title.isBlank()) return
        viewModelScope.launch { taskRepository.update(id, draft) }
    }

    fun setDone(id: Long, done: Boolean) {
        viewModelScope.launch { taskRepository.setDone(id, done) }
    }

    fun delete(id: Long) {
        viewModelScope.launch { taskRepository.delete(id) }
    }
}

private class DaySplit(val now: List<TaskWithArea>, val later: List<TaskWithArea>)

/**
 * Sorts what is dated for today or earlier into what the day holds now and what
 * it holds later on.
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
private fun splitDay(open: List<TaskWithArea>, today: Long, minute: Int): DaySplit {
    val now = mutableListOf<TaskWithArea>()
    val later = mutableListOf<TaskWithArea>()
    for (item in open) {
        val due = item.task.dueEpochDay ?: continue
        if (due > today) continue
        val repeats = item.task.repeats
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
    val byTime = compareBy<TaskWithArea>({ it.task.startMinuteOfDay ?: Int.MAX_VALUE })
    return DaySplit(now.sortedWith(byTime), later.sortedWith(byTime))
}

/**
 * What is still ahead, with a repeat counted once.
 *
 * Occurrences are written a week or more in advance so their reminders survive
 * an app that is never opened, but listing all of them would turn one habit
 * into seven reproaches. Only the next day of each repeat shows — which is also
 * how a repeat stays reachable on a day its window has already closed.
 */
private fun upcomingFrom(open: List<TaskWithArea>, today: Long): List<TaskWithArea> =
    open.filter { it.task.dueEpochDay?.let { due -> due > today } == true }
        .groupBy { it.task.seriesId }
        .flatMap { (seriesId, items) ->
            if (seriesId == null) items
            else listOfNotNull(items.minByOrNull { it.task.dueEpochDay ?: Long.MAX_VALUE })
        }
        .sortedWith(
            compareBy(
                { it.task.dueEpochDay ?: Long.MAX_VALUE },
                { it.task.startMinuteOfDay ?: Int.MAX_VALUE }
            )
        )
