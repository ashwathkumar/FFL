package com.ashwath.ffl.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Lays every pending alarm down again whenever the ground has moved under them.
 *
 * A reboot clears the system's alarm list outright, and replacing the APK
 * cancels this app's alarms. A clock or timezone change is subtler: the alarms
 * survive, but they point at the wrong moment. The digest is stored as an
 * absolute instant worked out from a local time, so flying two zones east would
 * have a 7:30 digest arrive at 5:30 until the app was next opened.
 *
 * Task reminders are pinned to the instant you picked rather than to a wall
 * clock, so re-arming them changes nothing. Only the digest actually moves.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action !in HANDLED) return

        val app = context.applicationContext
        val entry = EntryPointAccessors.fromApplication(app, ReceiverEntryPoint::class.java)
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                entry.reminderScheduler().rescheduleAll()
                // The clock moving also changes which windows have opened, and
                // a reboot leaves the widget showing whatever it last drew.
                runCatching { entry.ambientSurfaces().refreshWidgets() }
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        val HANDLED = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            // Both are exempt from the implicit-broadcast ban, so a manifest
            // receiver still hears them on O and up.
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED
        )
    }
}
