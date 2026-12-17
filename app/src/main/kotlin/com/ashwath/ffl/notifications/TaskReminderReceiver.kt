package com.ashwath.ffl.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import com.ashwath.ffl.data.model.Task
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class TaskReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getLongExtra(EXTRA_TASK_ID, -1L)
        if (taskId <= 0L) return

        val app = context.applicationContext
        val taskDao = EntryPointAccessors
            .fromApplication(app, ReceiverEntryPoint::class.java)
            .taskDao()
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val task = taskDao.getById(taskId)
                if (task != null && !task.isDone) {
                    NotificationManagerCompat.from(app).notify(
                        NotificationIds.TASK_BASE + taskId.toInt(),
                        buildTaskNotification(
                            context = app,
                            title = task.title,
                            // What it belongs to — notes if there are any,
                            // else the area — and, on a reminder set to ring
                            // early, what it is early for. Two notifications
                            // that say exactly the same thing fifteen minutes
                            // apart teach you to ignore both.
                            body = listOfNotNull(
                                startsAtLine(task),
                                task.notes ?: taskDao.areaNameFor(taskId)
                            ).joinToString(" · ").ifBlank { "A reminder you set" }
                        )
                    )
                }
                // Spent, so it cannot resurrect itself on the next reboot.
                taskDao.clearReminder(taskId)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val EXTRA_TASK_ID = "task_id"
    }
}

private val ClockFace: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a")

/**
 * "Starts at 9:00 AM", but only when that is news.
 *
 * A reminder that rings on time is already standing at the start, and
 * telling you so would be noise. One set to ring early has something to say.
 */
private fun startsAtLine(task: Task): String? {
    val due = task.dueEpochDay ?: return null
    val start = task.startMinuteOfDay ?: return null
    val startsAt = LocalDate.ofEpochDay(due)
        .atStartOfDay(ZoneId.systemDefault())
        .plusMinutes(start.toLong())
    // A minute of slack, so a reminder meant for the start does not call
    // itself early because the alarm fired a moment late or a moment soon.
    if (startsAt.toInstant().toEpochMilli() - System.currentTimeMillis() < 60_000L) return null
    return "Starts at " + startsAt.format(ClockFace)
}
