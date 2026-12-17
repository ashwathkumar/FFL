package com.ashwath.ffl.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ashwath.ffl.data.model.Period
import com.ashwath.ffl.data.model.PeriodReview
import com.ashwath.ffl.data.model.Tier
import com.ashwath.ffl.data.repository.ReviewRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ReviewUiState(
    val loading: Boolean = true,
    val review: PeriodReview? = null,
    /** Where each area is headed next, keyed by area id. */
    val tiers: Map<Long, Tier> = emptyMap(),
    val notes: String = "",
    /** The period about to open, as the screen last showed it. */
    val next: Period? = null,
    val closing: Boolean = false,
    /** Set once the period has actually closed, so the screen can leave. */
    val done: Boolean = false
)

@HiltViewModel
class ReviewViewModel @Inject constructor(
    private val reviewRepository: ReviewRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ReviewUiState())
    val uiState: StateFlow<ReviewUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val review = reviewRepository.reviewOfOpenPeriod()
            _uiState.update {
                it.copy(
                    loading = false,
                    review = review,
                    // Everything carries forward as it is until it is moved.
                    // A review that arrived with every area already blanked
                    // would be asking the user to rebuild the board, not to
                    // reconsider it.
                    tiers = review?.areas.orEmpty()
                        .associate { area -> area.area.id to area.tier },
                    notes = review?.period?.reviewNotes.orEmpty(),
                    next = review?.next
                )
            }
        }
    }

    fun setTier(areaId: Long, tier: Tier) {
        _uiState.update { it.copy(tiers = it.tiers + (areaId to tier)) }
    }

    fun setNotes(notes: String) {
        _uiState.update { it.copy(notes = notes) }
    }

    /**
     * A quarter is the default, never the unit. Whatever shape and name the
     * next stretch of time wants, it is set here before anything is written.
     */
    fun setNext(period: Period) {
        _uiState.update { it.copy(next = period) }
    }

    fun close() {
        if (_uiState.value.closing || _uiState.value.review == null) return
        _uiState.update { it.copy(closing = true) }
        viewModelScope.launch {
            val state = _uiState.value
            reviewRepository.close(
                notes = state.notes,
                tiers = state.tiers,
                next = state.next
            )
            _uiState.update { it.copy(closing = false, done = true) }
        }
    }
}
