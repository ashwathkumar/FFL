package com.ashwath.ffl.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ashwath.ffl.data.model.AreaAssignment
import com.ashwath.ffl.data.model.TaskWithArea
import com.ashwath.ffl.data.model.Tier
import com.ashwath.ffl.data.repository.CapacityRepository
import com.ashwath.ffl.data.repository.PlanRepository
import com.ashwath.ffl.data.repository.TaskRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

data class TodayUiState(
    val today: List<TaskWithArea> = emptyList(),
    val upcoming: List<TaskWithArea> = emptyList(),
    val anytime: List<TaskWithArea> = emptyList(),
    val doneToday: List<TaskWithArea> = emptyList(),
    val focusAreas: List<String> = emptyList(),
    val boardAreas: List<AreaAssignment> = emptyList(),
    val lowCapacity: Boolean = false,
    val loading: Boolean = true
) {
    val hasNothingOpen: Boolean
        get() = today.isEmpty() && upcoming.isEmpty() && anytime.isEmpty()
}

@HiltViewModel
class TodayViewModel @Inject constructor(
    private val taskRepository: TaskRepository,
    private val planRepository: PlanRepository,
    capacityRepository: CapacityRepository
) : ViewModel() {

    private val startOfToday: Long =
        LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    val uiState: StateFlow<TodayUiState> = combine(
        taskRepository.openTasks,
        taskRepository.doneSince(startOfToday),
        planRepository.openBoard,
        capacityRepository.openSpan
    ) { open, done, board, span ->
        val today = LocalDate.now().toEpochDay()
        TodayUiState(
            // Anything still open from an earlier day simply arrives in Today.
            // No "4 days late", no red: you already know, and saying it again
            // only adds the guilt this app is meant to do without.
            today = open.filter { task -> task.task.dueEpochDay?.let { it <= today } == true },
            upcoming = open.filter { task -> task.task.dueEpochDay?.let { it > today } == true },
            anytime = open.filter { it.task.dueEpochDay == null },
            doneToday = done,
            focusAreas = board.filter { it.tier == Tier.FOCUS }.map { it.area.name },
            boardAreas = board,
            lowCapacity = span != null,
            loading = false
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodayUiState())

    init {
        viewModelScope.launch { planRepository.ensureOpenPeriod() }
    }

    fun add(title: String, notes: String?, areaId: Long?, dueEpochDay: Long?, remindAtMs: Long?) {
        if (title.isBlank()) return
        viewModelScope.launch { taskRepository.add(title, notes, areaId, dueEpochDay, remindAtMs) }
    }

    fun update(
        id: Long,
        title: String,
        notes: String?,
        areaId: Long?,
        dueEpochDay: Long?,
        remindAtMs: Long?
    ) {
        if (title.isBlank()) return
        viewModelScope.launch {
            taskRepository.update(id, title, notes, areaId, dueEpochDay, remindAtMs)
        }
    }

    fun setDone(id: Long, done: Boolean) {
        viewModelScope.launch { taskRepository.setDone(id, done) }
    }

    fun delete(id: Long) {
        viewModelScope.launch { taskRepository.delete(id) }
    }
}
