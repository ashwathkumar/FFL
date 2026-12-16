package com.ashwath.ffl.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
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
                entryPoint.digestNotifier().post()
            } finally {
                // Exact alarms are one-shot, so tomorrow's is set here. In a
                // finally, because losing one day's digest to a bad read beats
                // losing every day after it too.
                runCatching { entryPoint.reminderScheduler().rescheduleDigest() }
                pending.finish()
            }
        }
    }
}
