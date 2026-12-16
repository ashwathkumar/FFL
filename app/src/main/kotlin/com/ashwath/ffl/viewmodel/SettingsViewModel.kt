package com.ashwath.ffl.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ashwath.ffl.data.repository.DigestSettings
import com.ashwath.ffl.data.repository.SettingsRepository
import com.ashwath.ffl.notifications.DigestNotifier
import com.ashwath.ffl.notifications.ReminderScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val scheduler: ReminderScheduler,
    private val digestNotifier: DigestNotifier
) : ViewModel() {

    val digest: StateFlow<DigestSettings> = settingsRepository.digest
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DigestSettings())

    fun setDigestEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setDigestEnabled(enabled)
            scheduler.scheduleDigest(settingsRepository.currentDigest())
            // The pin must not outlive the setting that put it there.
            if (!enabled) digestNotifier.clear()
        }
    }

    fun setDigestTime(hour: Int, minute: Int) {
        viewModelScope.launch {
            settingsRepository.setDigestTime(hour, minute)
            scheduler.scheduleDigest(settingsRepository.currentDigest())
        }
    }

    fun exactAlarmsAllowed(): Boolean = scheduler.canScheduleExact()
}
