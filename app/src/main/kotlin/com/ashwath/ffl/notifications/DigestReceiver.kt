package com.ashwath.ffl.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class DigestReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val entryPoint = EntryPointAccessors.fromApplication(app, ReceiverEntryPoint::class.java)
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val digest = entryPoint.digestBuilder().build()
                NotificationManagerCompat.from(app).notify(
                    NotificationIds.DIGEST,
                    buildNotification(app, Channels.DIGEST, digest.title, digest.body)
                )
            } finally {
                // Exact alarms are one-shot, so tomorrow's is set here.
                runCatching { entryPoint.reminderScheduler().rescheduleDigest() }
                pending.finish()
            }
        }
    }
}
