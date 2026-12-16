package com.ashwath.ffl.data.repository

import com.ashwath.ffl.data.db.PeriodDao
import com.ashwath.ffl.data.db.TaskDao
import com.ashwath.ffl.data.model.Task
import com.ashwath.ffl.data.model.TaskWithArea
import com.ashwath.ffl.notifications.DigestNotifier
import com.ashwath.ffl.notifications.ReminderScheduler
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import javax.inject.Inject
import javax.inject.Singleton

/** No period open yet means no assignments to join against. */
private const val NO_PERIOD = -1L

@Singleton
class TaskRepository @Inject constructor(
    private val taskDao: TaskDao,
    private val periodDao: PeriodDao,
    private val scheduler: ReminderScheduler,
    private val digestNotifier: DigestNotifier
) {

    @OptIn(ExperimentalCoroutinesApi::class)
    val openTasks: Flow<List<TaskWithArea>> = periodDao.observeOpen()
        .flatMapLatest { period -> taskDao.observeOpen(period?.id ?: NO_PERIOD) }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun doneSince(sinceMs: Long): Flow<List<TaskWithArea>> = periodDao.observeOpen()
        .flatMapLatest { period -> taskDao.observeDoneSince(period?.id ?: NO_PERIOD, sinceMs) }

    suspend fun add(
        title: String,
        notes: String?,
        areaId: Long?,
        dueEpochDay: Long?,
        remindAtMs: Long? = null
    ) {
        val id = taskDao.insert(
            Task(
                title = title.trim(),
                notes = notes?.trim()?.ifBlank { null },
                areaId = areaId,
                dueEpochDay = dueEpochDay,
                remindAtMs = remindAtMs
            )
        )
        remindAtMs?.let { scheduler.scheduleTask(id, it) }
        digestNotifier.refreshIfShowing()
    }

    suspend fun update(
        id: Long,
        title: String,
        notes: String?,
        areaId: Long?,
        dueEpochDay: Long?,
        remindAtMs: Long? = null
    ) {
        val existing = taskDao.getById(id) ?: return
        taskDao.update(
            existing.copy(
                title = title.trim(),
                notes = notes?.trim()?.ifBlank { null },
                areaId = areaId,
                dueEpochDay = dueEpochDay,
                remindAtMs = remindAtMs
            )
        )
        // Re-laid from scratch: the time may have moved, or been cleared.
        scheduler.cancelTask(id)
        remindAtMs?.let { scheduler.scheduleTask(id, it) }
        digestNotifier.refreshIfShowing()
    }

    suspend fun setDone(id: Long, done: Boolean) {
        taskDao.setCompleted(id, if (done) System.currentTimeMillis() else null)
        if (done) {
            // A finished task has nothing left to remind you about.
            scheduler.cancelTask(id)
            taskDao.clearReminder(id)
        }
        digestNotifier.refreshIfShowing()
    }

    suspend fun delete(id: Long) {
        scheduler.cancelTask(id)
        taskDao.delete(id)
        digestNotifier.refreshIfShowing()
    }
}
