package com.ashwath.ffl.notifications

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.ashwath.ffl.MainActivity
import com.ashwath.ffl.R

object Channels {
    const val DIGEST = "digest"
    const val TASKS = "task_reminders"

    fun create(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(
                DIGEST,
                "Daily digest",
                // DEFAULT, not HIGH: a summary of your own day should land
                // quietly, not interrupt it.
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "One look at the day, at the time you choose" }
        )
        manager.createNotificationChannel(
            NotificationChannel(
                TASKS,
                "Task reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply { description = "Reminders you set on individual tasks" }
        )
    }
}

object NotificationIds {
    const val DIGEST = 1
    /** Task notifications are keyed off the task id, kept clear of [DIGEST]. */
    const val TASK_BASE = 1_000
}

internal fun openAppIntent(context: Context): PendingIntent =
    PendingIntent.getActivity(
        context,
        0,
        Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

internal fun buildNotification(
    context: Context,
    channelId: String,
    title: String,
    body: String
): Notification =
    NotificationCompat.Builder(context, channelId)
        .setSmallIcon(R.drawable.ic_notification)
        .setContentTitle(title)
        .setContentText(body)
        .setStyle(NotificationCompat.BigTextStyle().bigText(body))
        .setContentIntent(openAppIntent(context))
        .setAutoCancel(true)
        .build()
