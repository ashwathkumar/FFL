package com.ashwath.ffl.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.ashwath.ffl.data.db.TaskDao
import com.ashwath.ffl.data.repository.DigestSettings
import com.ashwath.ffl.data.repository.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

private const val DIGEST_REQUEST_CODE = 0

/**
 * Alarms, not WorkManager: WorkManager is deferrable by design, which is the
 * one thing a 7:30 digest and a task reminder cannot be.
 *
 * Alarms do not survive a reboot or a force-stop, so [rescheduleAll] runs on
 * boot and on every app start.
 */
@Singleton
class ReminderScheduler @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val settingsRepository: SettingsRepository,
    private val taskDao: TaskDao
) {

    private val alarmManager: AlarmManager? =
        context.getSystemService(AlarmManager::class.java)

    fun scheduleDigest(settings: DigestSettings, from: LocalDateTime = LocalDateTime.now()) {
        if (!settings.enabled) {
            cancelDigest()
            return
        }
        var next = from.toLocalDate().atTime(settings.time)
        if (!next.isAfter(from)) next = next.plusDays(1)
        setExact(next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), digestIntent())
    }

    fun cancelDigest() {
        val pending = digestIntent()
        alarmManager?.cancel(pending)
        pending.cancel()
    }

    fun scheduleTask(taskId: Long, atMs: Long) {
        if (atMs <= System.currentTimeMillis()) return
        setExact(atMs, taskIntent(taskId))
    }

    fun cancelTask(taskId: Long) {
        val pending = taskIntent(taskId)
        alarmManager?.cancel(pending)
        pending.cancel()
    }

    suspend fun rescheduleAll() {
        scheduleDigest(settingsRepository.currentDigest())
        taskDao.getPendingReminders(System.currentTimeMillis()).forEach { task ->
            task.remindAtMs?.let { scheduleTask(task.id, it) }
        }
    }

    /** Called after the digest fires, to line up tomorrow's. */
    suspend fun rescheduleDigest() {
        scheduleDigest(settingsRepository.currentDigest())
    }

    private fun setExact(triggerAtMs: Long, pending: PendingIntent) {
        val manager = alarmManager ?: return
        val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            manager.canScheduleExactAlarms()
        if (exact) {
            manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pending)
        } else {
            // Degrade rather than crash: a digest a few minutes late still does
            // its job, and the Settings screen says exact alarms are off.
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pending)
        }
    }

    fun canScheduleExact(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            alarmManager?.canScheduleExactAlarms() == true

    private fun digestIntent(): PendingIntent = PendingIntent.getBroadcast(
        context,
        DIGEST_REQUEST_CODE,
        Intent(context, DigestReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun taskIntent(taskId: Long): PendingIntent = PendingIntent.getBroadcast(
        context,
        // Request code is what distinguishes one task's alarm from another's.
        NotificationIds.TASK_BASE + taskId.toInt(),
        Intent(context, TaskReminderReceiver::class.java)
            .putExtra(TaskReminderReceiver.EXTRA_TASK_ID, taskId),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    companion object {
        fun todayEpochDay(): Long = LocalDate.now().toEpochDay()
    }
}
