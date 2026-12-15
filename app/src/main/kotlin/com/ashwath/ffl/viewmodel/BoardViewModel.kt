package com.ashwath.ffl.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ashwath.ffl.data.model.AreaAssignment
import com.ashwath.ffl.data.model.LowCapacitySpan
import com.ashwath.ffl.data.model.Period
import com.ashwath.ffl.data.model.Tier
import com.ashwath.ffl.data.repository.CapacityRepository
import com.ashwath.ffl.data.repository.PlanRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class BoardUiState(
    val period: Period? = null,
    val focus: List<AreaAssignment> = emptyList(),
    val floor: List<AreaAssignment> = emptyList(),
    val later: List<AreaAssignment> = emptyList(),
    val lowCapacity: LowCapacitySpan? = null,
    val loading: Boolean = true
) {
    val isLowCapacity: Boolean get() = lowCapacity != null
    val isEmpty: Boolean get() = focus.isEmpty() && floor.isEmpty() && later.isEmpty()
}

@HiltViewModel
class BoardViewModel @Inject constructor(
    private val planRepository: PlanRepository,
    private val capacityRepository: CapacityRepository
) : ViewModel() {

    val uiState: StateFlow<BoardUiState> = combine(
        planRepository.openPeriod,
        planRepository.openBoard,
        capacityRepository.openSpan
    ) { period, board, span ->
        BoardUiState(
            period = period,
            focus = board.filter { it.tier == Tier.FOCUS },
            floor = board.filter { it.tier == Tier.FLOOR },
            later = board.filter { it.tier == Tier.LATER },
            lowCapacity = span,
            loading = false
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BoardUiState())

    init {
        viewModelScope.launch { planRepository.ensureOpenPeriod() }
    }

    fun addArea(name: String, tier: Tier, intention: String?) {
        if (name.isBlank()) return
        viewModelScope.launch { planRepository.addArea(name, tier, intention) }
    }

    fun updateArea(areaId: Long, name: String, tier: Tier, intention: String?) {
        if (name.isBlank()) return
        viewModelScope.launch {
            planRepository.renameArea(areaId, name)
            planRepository.moveTo(areaId, tier)
            planRepository.setIntention(areaId, intention)
        }
    }

    fun moveTo(areaId: Long, tier: Tier) {
        viewModelScope.launch { planRepository.moveTo(areaId, tier) }
    }

    fun archiveArea(areaId: Long) {
        viewModelScope.launch { planRepository.archiveArea(areaId) }
    }

    fun updatePeriod(period: Period) {
        viewModelScope.launch { planRepository.updatePeriod(period) }
    }

    fun startLowCapacity() {
        viewModelScope.launch { capacityRepository.start() }
    }

    fun endLowCapacity() {
        viewModelScope.launch { capacityRepository.end() }
    }
}
