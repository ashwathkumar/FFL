package com.ashwath.ffl.data.repository

import androidx.room.withTransaction
import com.ashwath.ffl.data.db.FflDatabase
import com.ashwath.ffl.data.db.PeriodDao
import com.ashwath.ffl.data.db.TaskDao
import com.ashwath.ffl.data.db.TaskListDao
import com.ashwath.ffl.data.model.TaskList
import com.ashwath.ffl.data.model.TaskListSummary
import com.ashwath.ffl.data.model.TaskWithArea
import com.ashwath.ffl.notifications.ReminderScheduler
import com.ashwath.ffl.surfaces.AmbientSurfaces
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import javax.inject.Inject
import javax.inject.Singleton

/** No period open yet means no assignments to join against. */
private const val NO_PERIOD = -1L

/**
 * What a list is about to lose, so the question can be asked properly.
 *
 * "Are you sure?" over an unnamed pile is a question nobody can answer. These
 * two numbers are what the dialog says out loud.
 */
data class ListDeletion(
    val list: TaskList,
    /** Tasks that live only here, and will go with it. */
    val goingAway: Int,
    /** Tasks that are dated or in Anytime, and will simply be cut loose. */
    val surviving: Int
) {
    val isEmpty: Boolean get() = goingAway == 0 && surviving == 0
}

@Singleton
class ListRepository @Inject constructor(
    private val database: FflDatabase,
    private val listDao: TaskListDao,
    private val taskDao: TaskDao,
    private val periodDao: PeriodDao,
    private val scheduler: ReminderScheduler,
    private val surfaces: AmbientSurfaces
) {

    val summaries: Flow<List<TaskListSummary>> = listDao.observeSummaries()

    fun observeList(id: Long): Flow<TaskList?> = listDao.observeById(id)

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeTasks(listId: Long): Flow<List<TaskWithArea>> = periodDao.observeOpen()
        .flatMapLatest { period -> taskDao.observeInList(period?.id ?: NO_PERIOD, listId) }

    suspend fun add(name: String, colorArgb: Int?): Long {
        val clean = name.trim()
        if (clean.isEmpty()) return 0
        return listDao.insert(
            TaskList(
                name = clean,
                colorArgb = colorArgb,
                sortOrder = listDao.maxSortOrder() + 1
            )
        )
    }

    suspend fun edit(id: Long, name: String, colorArgb: Int?) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        val list = listDao.getById(id) ?: return
        listDao.update(list.copy(name = clean, colorArgb = colorArgb))
        // A dated task wears its list's name and colour in the day, so the
        // day is stale.
        surfaces.refresh()
    }

    /** What deleting [id] would cost, for the confirmation to quote. */
    suspend fun deletionOf(id: Long): ListDeletion? {
        val list = listDao.getById(id) ?: return null
        val total = taskDao.countInList(id)
        val goingAway = taskDao.listOnlyTasks(id).size
        return ListDeletion(
            list = list,
            goingAway = goingAway,
            surviving = total - goingAway
        )
    }

    /**
     * Deletes a list, and with it everything that lived only inside it.
     *
     * The alternative was emptying it into Anytime, which is the clutter a
     * list exists to prevent — a forty-item project arriving in the bucket
     * kept for loose odds and ends, removable only one row at a time. So the
     * undated contents go, and the confirmation says so plainly beforehand.
     *
     * What does not go is anything already visible elsewhere: a task with a
     * date is on a day you were counting on, and one you put in Anytime
     * yourself is somewhere you chose. Those are cut loose and keep going.
     */
    suspend fun delete(id: Long) {
        database.withTransaction {
            taskDao.listOnlyTasks(id).forEach { scheduler.cancelTask(it.id) }
            taskDao.deleteListOnlyTasks(id)
            taskDao.detachFromList(id)
            listDao.delete(id)
        }
        surfaces.refresh()
    }
}
