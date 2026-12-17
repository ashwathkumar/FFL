package com.ashwath.ffl.data.repository

import com.ashwath.ffl.data.db.PeriodDao
import com.ashwath.ffl.data.db.TaskDao
import com.ashwath.ffl.data.db.TaskSeriesDao
import com.ashwath.ffl.data.model.Task
import com.ashwath.ffl.data.model.TaskDraft
import com.ashwath.ffl.data.model.TaskSeries
import com.ashwath.ffl.data.model.TaskWithArea
import com.ashwath.ffl.surfaces.AmbientSurfaces
import com.ashwath.ffl.notifications.ReminderScheduler
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flatMapLatest
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/** No period open yet means no assignments to join against. */
private const val NO_PERIOD = -1L

/** How often the date is re-read while the day's tasks are being watched. */
private const val DAY_CHECK_MS = 5 * 60 * 1000L

@Singleton
class TaskRepository @Inject constructor(
    private val taskDao: TaskDao,
    private val seriesDao: TaskSeriesDao,
    private val periodDao: PeriodDao,
    private val scheduler: ReminderScheduler,
    private val materialiser: SeriesMaterialiser,
    private val surfaces: AmbientSurfaces
) {

    /**
     * Which day it is, re-asked while anyone is watching.
     *
     * Coarse on purpose: all it moves is the floor under [openTasks], and a
     * floor a few minutes stale only lets through rows the screen discards
     * anyway. Exactness at the stroke of midnight belongs to `shapeOfDay`,
     * which runs on the half-minute.
     */
    private val today: Flow<Long> = flow {
        while (true) {
            emit(LocalDate.now().toEpochDay())
            delay(DAY_CHECK_MS)
        }
    }.distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    val openTasks: Flow<List<TaskWithArea>> =
        combine(periodDao.observeOpen(), today) { period, day ->
            (period?.id ?: NO_PERIOD) to day
        }.flatMapLatest { (periodId, day) -> taskDao.observeOpen(periodId, day) }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun doneSince(sinceMs: Long): Flow<List<TaskWithArea>> = periodDao.observeOpen()
        .flatMapLatest { period -> taskDao.observeDoneSince(period?.id ?: NO_PERIOD, sinceMs) }

    /** Writes any days of a repeat that are due and not yet written. */
    suspend fun fillSeries() = materialiser.fill()

    suspend fun add(draft: TaskDraft) {
        val clean = draft.cleaned()
        if (clean.repeat != null) {
            startSeries(clean, from = clean.dueEpochDay ?: LocalDate.now().toEpochDay())
        } else {
            val id = taskDao.insert(
                Task(
                    title = clean.title,
                    notes = clean.notes,
                    areaId = clean.areaId,
                    dueEpochDay = clean.dueEpochDay,
                    remindAtMs = clean.remindAtMs,
                    startMinuteOfDay = clean.startMinuteOfDay,
                    endMinuteOfDay = clean.endMinuteOfDay,
                    countsTowardDay = clean.countsTowardDay,
                    listId = clean.listId,
                    anytime = clean.anytime,
                    sortOrder = clean.listId?.let { taskDao.maxSortOrderInList(it) + 1 } ?: 0
                )
            )
            clean.remindAtMs?.let { scheduler.scheduleTask(id, it) }
        }
        surfaces.refresh()
    }

    /**
     * Saves an edit.
     *
     * A repeat is one thing, not a pile of copies, so editing any day of it
     * edits the repeat: the series takes the change and so does every day from
     * this one on that is still open. Days already finished keep what they
     * said when you did them.
     */
    suspend fun update(id: Long, draft: TaskDraft) {
        val existing = taskDao.getById(id) ?: return
        val clean = draft.cleaned()
        val seriesId = existing.seriesId

        when {
            seriesId != null && clean.repeat == null -> stopRepeating(existing)
            seriesId != null -> carryToSeries(seriesId, existing, clean)
            clean.repeat != null -> {
                // A one-off becoming a repeat: the series starts on this task's
                // own day and adopts the row that is already there.
                val day = clean.dueEpochDay ?: LocalDate.now().toEpochDay()
                val newId = startSeries(clean, from = day, adopting = existing.id)
                taskDao.update(existing.copy(seriesId = newId))
            }
        }

        val reminder = if (clean.repeat != null) {
            // A repeat rings at its start, every time it comes round; a fixed
            // instant would only ever have been right once.
            seriesFor(taskDao.getById(id))?.reminderFor(LocalDate.ofEpochDay(
                clean.dueEpochDay ?: LocalDate.now().toEpochDay()
            ))?.takeIf { it > System.currentTimeMillis() }
        } else {
            clean.remindAtMs
        }

        taskDao.update(
            (taskDao.getById(id) ?: existing).copy(
                title = clean.title,
                notes = clean.notes,
                areaId = clean.areaId,
                dueEpochDay = clean.dueEpochDay,
                remindAtMs = reminder,
                startMinuteOfDay = clean.startMinuteOfDay,
                endMinuteOfDay = clean.endMinuteOfDay,
                countsTowardDay = clean.countsTowardDay,
                listId = clean.listId,
                anytime = clean.anytime
            )
        )
        // Re-laid from scratch: the time may have moved, or been cleared.
        scheduler.cancelTask(id)
        reminder?.let { scheduler.scheduleTask(id, it) }
        surfaces.refresh()
    }

    suspend fun setDone(id: Long, done: Boolean) {
        taskDao.setCompleted(id, if (done) System.currentTimeMillis() else null)
        if (done) {
            // A finished task has nothing left to remind you about.
            scheduler.cancelTask(id)
            taskDao.clearReminder(id)
        }
        surfaces.refresh()
    }

    /**
     * Removes a task. For one day of a repeat this removes the repeat: that is
     * what deleting a recurring thing means to a person. Days already finished
     * are cut loose rather than erased, so the history stays honest.
     */
    suspend fun delete(id: Long) {
        val existing = taskDao.getById(id)
        val seriesId = existing?.seriesId
        if (seriesId != null) {
            clearSeriesFrom(seriesId, fromDay = Long.MIN_VALUE)
            taskDao.detachFromSeries(seriesId)
            seriesDao.delete(seriesId)
        } else {
            scheduler.cancelTask(id)
            taskDao.delete(id)
        }
        surfaces.refresh()
    }

    private suspend fun startSeries(
        draft: TaskDraft,
        from: Long,
        adopting: Long? = null
    ): Long {
        val repeat = draft.repeat ?: return 0
        val seriesId = seriesDao.insert(
            TaskSeries(
                title = draft.title,
                notes = draft.notes,
                areaId = draft.areaId,
                rule = repeat.rule,
                weekdays = repeat.weekdays,
                dayOfMonth = repeat.dayOfMonth,
                startEpochDay = from,
                startMinuteOfDay = draft.startMinuteOfDay,
                endMinuteOfDay = draft.endMinuteOfDay,
                remindAtStart = draft.remindAtStart && draft.startMinuteOfDay != null,
                remindLeadMinutes = draft.remindLeadMinutes,
                countsTowardDay = draft.countsTowardDay,
                // The first day is still to be written, unless a row for it is
                // already here and being adopted.
                filledThroughEpochDay = if (adopting != null) from else from - 1
            )
        )
        seriesDao.getById(seriesId)?.let { materialiser.fill(it) }
        return seriesId
    }

    /** The repeat ends; this day stays on as a plain task, later days go. */
    private suspend fun stopRepeating(occurrence: Task) {
        val seriesId = occurrence.seriesId ?: return
        clearSeriesFrom(seriesId, fromDay = (occurrence.dueEpochDay ?: 0) + 1)
        taskDao.detachFromSeries(seriesId)
        seriesDao.delete(seriesId)
    }

    private suspend fun carryToSeries(seriesId: Long, occurrence: Task, draft: TaskDraft) {
        val repeat = draft.repeat ?: return
        val series = seriesDao.getById(seriesId) ?: return
        val updated = series.copy(
            title = draft.title,
            notes = draft.notes,
            areaId = draft.areaId,
            rule = repeat.rule,
            weekdays = repeat.weekdays,
            dayOfMonth = repeat.dayOfMonth,
            startMinuteOfDay = draft.startMinuteOfDay,
            endMinuteOfDay = draft.endMinuteOfDay,
            remindAtStart = draft.remindAtStart && draft.startMinuteOfDay != null,
            remindLeadMinutes = draft.remindLeadMinutes,
            countsTowardDay = draft.countsTowardDay
        )
        seriesDao.update(updated)

        // Days after this one are thrown away and written again, so a changed
        // rule lands on the right days rather than the old ones.
        val nextDay = (occurrence.dueEpochDay ?: 0) + 1
        if (updated.rule != series.rule ||
            updated.weekdays != series.weekdays ||
            updated.dayOfMonth != series.dayOfMonth
        ) {
            clearSeriesFrom(seriesId, nextDay)
            seriesDao.setFilledThrough(seriesId, nextDay - 1)
        } else {
            taskDao.openOccurrencesFrom(seriesId, nextDay).forEach { later ->
                val remindAt = later.dueEpochDay
                    ?.let { updated.reminderFor(LocalDate.ofEpochDay(it)) }
                    ?.takeIf { it > System.currentTimeMillis() }
                taskDao.update(
                    later.copy(
                        title = updated.title,
                        notes = updated.notes,
                        areaId = updated.areaId,
                        startMinuteOfDay = updated.startMinuteOfDay,
                        endMinuteOfDay = updated.endMinuteOfDay,
                        countsTowardDay = updated.countsTowardDay,
                        remindAtMs = remindAt
                    )
                )
                scheduler.cancelTask(later.id)
                remindAt?.let { scheduler.scheduleTask(later.id, it) }
            }
        }
        seriesDao.getById(seriesId)?.let { materialiser.fill(it) }
    }

    /** Drops open occurrences from [fromDay] on, alarms and all. */
    private suspend fun clearSeriesFrom(seriesId: Long, fromDay: Long) {
        taskDao.openOccurrencesFrom(seriesId, fromDay)
            .forEach { scheduler.cancelTask(it.id) }
        taskDao.deleteOpenOccurrencesFrom(seriesId, fromDay)
    }

    private suspend fun seriesFor(task: Task?): TaskSeries? =
        task?.seriesId?.let { seriesDao.getById(it) }

    private fun TaskDraft.cleaned(): TaskDraft = copy(
        title = title.trim(),
        notes = notes?.trim()?.ifBlank { null },
        // An end before its start is a slip, not a window.
        endMinuteOfDay = endMinuteOfDay?.takeIf { end ->
            startMinuteOfDay?.let { end > it } == true
        },
        // A repeat is something the day brings round, not a body of work to
        // get through, and a daily one would put a row in its list for every
        // day of its life. The editor keeps the two fields apart; this is
        // the backstop behind it.
        listId = if (repeat != null) null else listId,
        // Belt and braces against a task that exists on no screen: with no
        // list to sit in and no date to arrive on, Anytime is all that is
        // left, so being outside a list forces it.
        anytime = anytime || listId == null || repeat != null
    )
}
