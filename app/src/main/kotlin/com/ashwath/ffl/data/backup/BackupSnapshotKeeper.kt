package com.ashwath.ffl.data.backup

import com.ashwath.ffl.data.db.FflDatabase
import com.ashwath.ffl.di.ApplicationScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/** How long to wait for the typing to stop before writing the copy again. */
private const val QUIET_MS = 3_000L

/**
 * Keeps the system's copy in step with the data, without anyone remembering to.
 *
 * The alternative was a line at every place that writes something — and there
 * are a dozen of those, in repositories, a widget action and two alarm
 * receivers. One of them would eventually be added without the line, and the
 * failure would be a backup that is quietly a week old. Room already knows
 * when a table changed, so the signal is taken from there instead.
 *
 * Writes are coalesced: ticking five tasks off in a row is one write, not
 * five, and nothing waits on it either way.
 *
 * It also writes once shortly after every launch, whether anything changed or
 * not. That is what gets a copy onto a phone where this version was installed
 * over an older one, and it means a change that somehow slipped past the
 * tracker costs a stale copy until the next launch rather than forever.
 */
@Singleton
class BackupSnapshotKeeper @Inject constructor(
    private val database: FflDatabase,
    private val backupRepository: BackupRepository,
    @param:ApplicationScope private val scope: CoroutineScope
) {
    private val changes = Channel<Unit>(Channel.CONFLATED)
    private var started = false

    fun start() {
        if (started) return
        started = true

        scope.launch {
            database.invalidationTracker.createFlow(*WATCHED, emitInitialState = true)
                .collect { changes.trySend(Unit) }
        }

        scope.launch {
            for (ignored in changes) {
                // Let a burst finish before paying for it once.
                delay(QUIET_MS)
                while (changes.tryReceive().isSuccess) Unit
                backupRepository.refreshSnapshot()
            }
        }
    }

    private companion object {
        val WATCHED = arrayOf(
            "areas", "periods", "assignments", "low_capacity_spans", "task_series",
            "tasks", "task_lists"
        )
    }
}
