package com.ashwath.ffl.notifications

import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationManagerCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Owns the one pinned digest notification.
 *
 * Because it stays in the shade rather than flashing past, it has to keep
 * telling the truth: "3 tasks" was right at 7:30 and is a lie by lunchtime.
 * Anything that changes what the digest says calls [refreshIfShowing].
 */
@Singleton
class DigestNotifier @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val digestBuilder: DigestBuilder
) {

    suspend fun post() {
        val digest = digestBuilder.build()
        NotificationManagerCompat.from(context).notify(
            NotificationIds.DIGEST,
            buildDigestNotification(context, digest.title, digest.body)
        )
    }

    /**
     * Rewrites the digest only if it is actually on screen. Posting one the
     * user had swallowed, or had never asked for, would be the app nagging.
     */
    suspend fun refreshIfShowing() {
        if (isShowing()) post()
    }

    /** For when the digest is switched off: the pin must not outlive it. */
    fun clear() {
        NotificationManagerCompat.from(context).cancel(NotificationIds.DIGEST)
    }

    private fun isShowing(): Boolean {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return false
        return manager.activeNotifications.any { it.id == NotificationIds.DIGEST }
    }
}
