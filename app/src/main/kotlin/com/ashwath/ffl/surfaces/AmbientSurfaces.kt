package com.ashwath.ffl.surfaces

import android.content.Context
import androidx.glance.appwidget.updateAll
import com.ashwath.ffl.notifications.DigestNotifier
import com.ashwath.ffl.widget.TodayWidget
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The places the app speaks from when nobody has it open: the pinned digest and
 * any home screen widgets.
 *
 * Both are stale the moment anything changes, and a notification or a widget
 * that quietly lies about the day is worse than one that is not there. So every
 * write goes through here afterwards.
 *
 * [DigestNotifier] only rewrites a digest that is already on screen — posting
 * one you had swiped away would be the app nagging. A widget has no such
 * question: it is on screen because you put it there.
 */
@Singleton
class AmbientSurfaces @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val digestNotifier: DigestNotifier
) {
    suspend fun refresh() {
        digestNotifier.refreshIfShowing()
        // No widget added yet is the normal case, and updateAll is happy with
        // it; a failure here must never take a save down with it.
        runCatching { TodayWidget().updateAll(context) }
    }

    /** For the daily alarm and for boot, where the digest is posted outright. */
    suspend fun refreshWidgets() {
        runCatching { TodayWidget().updateAll(context) }
    }
}
