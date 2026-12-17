package com.ashwath.ffl.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ashwath.ffl.data.model.Mirror
import com.ashwath.ffl.data.model.Tier
import com.ashwath.ffl.data.repository.MirrorRepository
import com.ashwath.ffl.data.repository.PlanRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MirrorUiState(
    val loading: Boolean = true,
    val mirror: Mirror? = null
)

@HiltViewModel
class MirrorViewModel @Inject constructor(
    private val mirrorRepository: MirrorRepository,
    private val planRepository: PlanRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(MirrorUiState())
    val uiState: StateFlow<MirrorUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    /**
     * The one thing this screen can change, and only when asked.
     *
     * Moving an area is the answer to the single question the mirror is
     * allowed to put: not "why has this slipped", but "is this still a
     * Focus". Having said yes to that, the board should already agree with
     * you, so the row is re-read rather than left showing the old tier.
     */
    fun moveTo(areaId: Long, tier: Tier) {
        viewModelScope.launch {
            planRepository.moveTo(areaId, tier)
            load()
        }
    }

    private fun load() {
        viewModelScope.launch {
            val mirror = mirrorRepository.mirrorOfOpenPeriod()
            _uiState.update { it.copy(loading = false, mirror = mirror) }
        }
    }
}
