package com.ashwath.ffl.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ashwath.ffl.data.db.TaskDao
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * Which days already have something waiting on them.
 *
 * Its own small model rather than another field on the screens' state,
 * because the calendar is the only thing that wants it and it is wanted from
 * two different screens.
 *
 * A set of days, never counts. "Something is already here" helps while you
 * are choosing a day; "4 tasks" would be a verdict on a day you have not
 * lived yet.
 */
@HiltViewModel
class DayMarksViewModel @Inject constructor(taskDao: TaskDao) : ViewModel() {

    val busyDays: StateFlow<Set<Long>> = taskDao.observeOpenDueDays()
        .map { it.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())
}
