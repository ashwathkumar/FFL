package com.ashwath.ffl.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ashwath.ffl.data.model.TaskListSummary
import com.ashwath.ffl.data.repository.ListRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ListsUiState(
    val lists: List<TaskListSummary> = emptyList(),
    val loading: Boolean = true
)

@HiltViewModel
class ListsViewModel @Inject constructor(
    private val listRepository: ListRepository
) : ViewModel() {

    val uiState: StateFlow<ListsUiState> = listRepository.summaries
        .map { ListsUiState(lists = it, loading = false) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ListsUiState())

    fun addList(name: String, colorArgb: Int?) {
        viewModelScope.launch { listRepository.add(name, colorArgb) }
    }
}
