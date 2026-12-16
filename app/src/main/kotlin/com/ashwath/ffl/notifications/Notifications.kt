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
    /**
     * A channel's importance is fixed when it is created and belongs to the
     * user from then on, so quietening the digest takes a new channel rather
     * than an edit to the old one. [LEGACY_DIGEST] is deleted on the way past.
     */
    const val DIGEST = "digest_quiet"
    const val TASKS = "task_reminders"

    private const val LEGACY_DIGEST = "digest"

    fun create(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.deleteNotificationChannel(LEGACY_DIGEST)
        manager.createNotificationChannel(
            NotificationChannel(
                DIGEST,
                "Daily digest",
                // LOW, not DEFAULT: this one is pinned to the shade all day, so
                // it must never make a sound. DEFAULT still plays a tone.
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "One quiet look at the day, kept in the shade"
                // A permanent notification would otherwise mean a permanent dot
                // on the launcher icon.
                setShowBadge(false)
            }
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

private fun base(
    context: Context,
    channelId: String,
    title: String,
    body: String
): NotificationCompat.Builder =
    NotificationCompat.Builder(context, channelId)
        .setSmallIcon(R.drawable.ic_notification)
        .setContentTitle(title)
        .setContentText(body)
        .setStyle(NotificationCompat.BigTextStyle().bigText(body))
        .setContentIntent(openAppIntent(context))

/**
 * Pinned, because it is a status line for the day rather than an event that
 * happened at 7:30. Tapping it opens the app and leaves it in place.
 *
 * Android 14 made FLAG_ONGOING_EVENT dismissable on purpose, so a deliberate
 * swipe still clears it. That is the platform's call to make, and re-posting
 * it from a delete intent to win the argument would be exactly the kind of
 * app this one is not.
 */
internal fun buildDigestNotification(context: Context, title: String, body: String): Notification =
    base(context, Channels.DIGEST, title, body)
        .setOngoing(true)
        .setAutoCancel(false)
        // It is rewritten whenever the day changes under it; each rewrite
        // should be silent.
        .setOnlyAlertOnce(true)
        .setShowWhen(false)
        .build()

internal fun buildTaskNotification(context: Context, title: String, body: String): Notification =
    base(context, Channels.TASKS, title, body)
        .setAutoCancel(true)
        .build()
