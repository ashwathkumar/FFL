package com.ashwath.ffl.data.repository

import com.ashwath.ffl.data.db.TaskDao
import com.ashwath.ffl.data.db.TaskSeriesDao
import com.ashwath.ffl.data.model.RepeatRule
import com.ashwath.ffl.data.model.Task
import com.ashwath.ffl.data.model.TaskSeries
import com.ashwath.ffl.notifications.ReminderScheduler
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/**
 * How far ahead occurrences are written, per rule.
 *
 * Far enough that reminders are armed even if the app is never opened, and that
 * every repeat always has a next day somewhere to be reached by — a monthly one
 * would otherwise go missing from the app for weeks at a stretch. Not so far
 * that the table fills with days nobody has come to. Upcoming shows only the
 * first of them, so the extra rows never read as a backlog.
 */
private fun TaskSeries.horizonDays(): Long = when (rule) {
    RepeatRule.DAILY -> 7L
    RepeatRule.WEEKLY -> 21L
    RepeatRule.MONTHLY -> 70L
}

/**
 * Turns repeat rules into the real [Task] rows a day is made of.
 *
 * Idempotent and cheap: it asks each series which days it already has and
 * writes only what is missing, so calling it on every app open, and again when
 * the digest fires, costs a query on a small table.
 */
@Singleton
class SeriesMaterialiser @Inject constructor(
    private val seriesDao: TaskSeriesDao,
    private val taskDao: TaskDao,
    private val scheduler: ReminderScheduler
) {

    suspend fun fill(today: LocalDate = LocalDate.now()) {
        seriesDao.getAll().forEach { fill(it, today) }
    }

    suspend fun fill(series: TaskSeries, today: LocalDate = LocalDate.now()) {
        val horizon = today.plusDays(series.horizonDays())
        // Never backfill. A day that has already gone by cannot be done, and
        // writing it in now would only drop a row into Today that rolls
        // straight back out — which is exactly the reproach this app is for
        // doing without.
        var day = maxOf(LocalDate.ofEpochDay(series.filledThroughEpochDay + 1), today)
        if (day > horizon) return

        val already = taskDao.occurrenceDaysFor(series.id, day.toEpochDay()).toSet()
        val now = System.currentTimeMillis()
        while (day <= horizon) {
            if (series.occursOn(day) && day.toEpochDay() !in already) {
                val remindAt = series.reminderFor(day)?.takeIf { it > now }
                val id = taskDao.insert(
                    Task(
                        title = series.title,
                        notes = series.notes,
                        areaId = series.areaId,
                        dueEpochDay = day.toEpochDay(),
                        remindAtMs = remindAt,
                        seriesId = series.id,
                        startMinuteOfDay = series.startMinuteOfDay,
                        endMinuteOfDay = series.endMinuteOfDay,
                        countsTowardDay = series.countsTowardDay
                    )
                )
                remindAt?.let { scheduler.scheduleTask(id, it) }
            }
            day = day.plusDays(1)
        }
        seriesDao.setFilledThrough(series.id, horizon.toEpochDay())
    }
}

/** The instant a day's occurrence should ring, if the series asks for one. */
internal fun TaskSeries.reminderFor(day: LocalDate): Long? {
    if (!remindAtStart) return null
    val minute = startMinuteOfDay ?: return null
    // The lead comes off each occurrence rather than off one stored instant,
    // which is the whole reason it is kept as minutes.
    return day.atStartOfDay(ZoneId.systemDefault())
        .plusMinutes(minute.toLong() - remindLeadMinutes.toLong())
        .toInstant()
        .toEpochMilli()
}
