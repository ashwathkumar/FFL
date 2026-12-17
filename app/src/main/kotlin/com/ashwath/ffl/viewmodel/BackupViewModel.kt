package com.ashwath.ffl.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ashwath.ffl.data.backup.Backup
import com.ashwath.ffl.data.backup.BackupFormatException
import com.ashwath.ffl.data.backup.BackupRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** A file that has been read and understood, waiting on a yes. */
data class PendingRestore(
    val backup: Backup,
    val areas: Int,
    val tasks: Int,
    val repeats: Int,
    val lists: Int
)

data class BackupUiState(
    val busy: Boolean = false,
    /** What just happened, said once. Null the rest of the time. */
    val note: String? = null,
    val problem: String? = null,
    val pending: PendingRestore? = null,
    val shareUri: Uri? = null,
    /** When the system's own copy was last refreshed, if it has been. */
    val snapshotAtMs: Long? = null
)

@HiltViewModel
class BackupViewModel @Inject constructor(
    private val backupRepository: BackupRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(BackupUiState())
    val uiState: StateFlow<BackupUiState> = _uiState.asStateFlow()

    init {
        refreshSnapshotTime()
    }

    fun suggestedFileName(): String = backupRepository.suggestedFileName()

    fun saveTo(uri: Uri) = work {
        backupRepository.exportTo(uri)
        _uiState.update { it.copy(note = "Copy saved.") }
    }

    fun share() = work {
        val uri = backupRepository.exportForSharing()
        _uiState.update { it.copy(shareUri = uri) }
    }

    fun shareHandled() {
        _uiState.update { it.copy(shareUri = null) }
    }

    /**
     * Reads the file and holds it, rather than applying it.
     *
     * A restore throws away everything that is here now, so the person gets to
     * see what they picked — how much is in it, and when it was written —
     * before that happens. Reading first also means a file that turns out not
     * to be a backup is refused without anything having been touched.
     */
    fun examine(uri: Uri) = work {
        val backup = backupRepository.readFrom(uri)
        _uiState.update {
            it.copy(
                pending = PendingRestore(
                    backup = backup,
                    areas = backup.rows.areas.size,
                    tasks = backup.rows.tasks.size,
                    repeats = backup.rows.series.size,
                    lists = backup.rows.lists.size
                )
            )
        }
    }

    fun cancelRestore() {
        _uiState.update { it.copy(pending = null) }
    }

    fun confirmRestore() {
        val pending = _uiState.value.pending ?: return
        _uiState.update { it.copy(pending = null) }
        work {
            backupRepository.restore(pending.backup)
            _uiState.update { it.copy(note = "Your data is back.") }
        }
    }

    fun noteRead() {
        _uiState.update { it.copy(note = null, problem = null) }
    }

    private fun refreshSnapshotTime() {
        viewModelScope.launch {
            val at = backupRepository.snapshotWrittenAtMs()
            _uiState.update { it.copy(snapshotAtMs = at) }
        }
    }

    /**
     * Runs [block], and turns whatever went wrong into one plain sentence.
     *
     * A picked file can be gone, unreadable, on a disconnected share, or not a
     * backup at all, and none of those is worth a different screen. What the
     * person needs to know is that nothing happened.
     */
    private fun work(block: suspend () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true, note = null, problem = null) }
            val problem = runCatching { block() }.exceptionOrNull()?.let { cause ->
                when (cause) {
                    is BackupFormatException -> cause.message
                    else -> "That did not work: " + (cause.message ?: "unknown reason") + "."
                }
            }
            _uiState.update { it.copy(busy = false, problem = problem) }
            refreshSnapshotTime()
        }
    }
}
