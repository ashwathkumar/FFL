package com.ashwath.ffl.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ashwath.ffl.data.model.TaskDraft
import com.ashwath.ffl.data.model.TaskList
import com.ashwath.ffl.data.model.TaskWithArea
import com.ashwath.ffl.data.repository.ListDeletion
import com.ashwath.ffl.data.repository.ListRepository
import com.ashwath.ffl.data.repository.TaskRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ListDetailUiState(
    val list: TaskList? = null,
    val open: List<TaskWithArea> = emptyList(),
    val done: List<TaskWithArea> = emptyList(),
    val loading: Boolean = true
) {
    val isEmpty: Boolean get() = open.isEmpty() && done.isEmpty()
}

@HiltViewModel
class ListDetailViewModel @Inject constructor(
    private val listRepository: ListRepository,
    private val taskRepository: TaskRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val listId: Long = savedStateHandle.get<String>("listId")?.toLongOrNull() ?: 0L

    val uiState: StateFlow<ListDetailUiState> = combine(
        listRepository.observeList(listId),
        listRepository.observeTasks(listId)
    ) { list, tasks ->
        ListDetailUiState(
            list = list,
            open = tasks.filter { !it.task.isDone },
            done = tasks.filter { it.task.isDone },
            loading = false
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ListDetailUiState())

    /** What deleting would cost, once asked for; null while it has not been. */
    private val _deletion = MutableStateFlow<ListDeletion?>(null)
    val deletion: StateFlow<ListDeletion?> = _deletion.asStateFlow()

    fun addTask(draft: TaskDraft) {
        viewModelScope.launch { taskRepository.add(draft.copy(listId = listId)) }
    }

    fun updateTask(id: Long, draft: TaskDraft) {
        viewModelScope.launch { taskRepository.update(id, draft) }
    }

    fun setDone(id: Long, done: Boolean) {
        viewModelScope.launch { taskRepository.setDone(id, done) }
    }

    fun deleteTask(id: Long) {
        viewModelScope.launch { taskRepository.delete(id) }
    }

    fun edit(name: String, colorArgb: Int?) {
        viewModelScope.launch { listRepository.edit(listId, name, colorArgb) }
    }

    fun askToDelete() {
        viewModelScope.launch { _deletion.value = listRepository.deletionOf(listId) }
    }

    fun cancelDelete() {
        _deletion.value = null
    }

    fun confirmDelete(onGone: () -> Unit) {
        viewModelScope.launch {
            listRepository.delete(listId)
            _deletion.value = null
            onGone()
        }
    }
}
