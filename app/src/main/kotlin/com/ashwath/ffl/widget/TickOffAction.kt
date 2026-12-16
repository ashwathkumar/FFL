package com.ashwath.ffl.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.appwidget.action.ActionCallback
import dagger.hilt.android.EntryPointAccessors

private val TaskIdKey = ActionParameters.Key<Long>("taskId")

internal fun taskParameters(id: Long): ActionParameters = actionParametersOf(TaskIdKey to id)

/**
 * Ticking something off from the home screen, without opening anything.
 *
 * The row then leaves the widget, because the widget lists what is still to do.
 * Un-ticking lives in the app, where there is room to show what you finished.
 */
class TickOffAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val id = parameters[TaskIdKey] ?: return
        EntryPointAccessors
            .fromApplication(context.applicationContext, WidgetEntryPoint::class.java)
            .taskRepository()
            .setDone(id, true)
        TodayWidget().update(context, glanceId)
    }
}
