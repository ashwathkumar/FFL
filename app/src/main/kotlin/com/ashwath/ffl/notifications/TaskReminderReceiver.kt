package com.ashwath.ffl.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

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
                        buildNotification(
                            context = app,
                            channelId = Channels.TASKS,
                            title = task.title,
                            // Notes if there are any, else the area, so the
                            // notification says what this belongs to.
                            body = task.notes
                                ?: taskDao.areaNameFor(taskId)
                                ?: "A reminder you set"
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
