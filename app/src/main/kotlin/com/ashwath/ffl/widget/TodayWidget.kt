package com.ashwath.ffl.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.glance.GlanceId
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.CheckBox
import androidx.glance.appwidget.CheckboxDefaults
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ashwath.ffl.AppIntents
import com.ashwath.ffl.MainActivity
import com.ashwath.ffl.R

/** Below this there is only room for the list itself. */
private val ROOM_FOR_A_HEADER = 120.dp

class TodayWidget : GlanceAppWidget() {

    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val first = loadWidgetDay(context)
        val days = widgetDayFlow(context)
        provideContent {
            val day by days.collectAsState(first)
            WidgetBody(day)
        }
    }
}

class TodayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodayWidget()
}

@Composable
private fun WidgetBody(day: WidgetDay) {
    val tall = LocalSize.current.height >= ROOM_FOR_A_HEADER
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(R.drawable.widget_background))
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .clickable(actionStartActivity<MainActivity>())
    ) {
        if (tall) Header(day)
        if (day.tasks.isEmpty() && day.repeating == 0) {
            Text(
                text = if (day.easing) "Easing off" else "Nothing scheduled",
                style = TextStyle(color = WidgetPalette.muted, fontSize = 13.sp),
                modifier = GlanceModifier.padding(top = 6.dp)
            )
        } else if (day.tasks.isNotEmpty()) {
            // Weighted rather than filling, so the line below keeps its
            // place at the foot instead of being scrolled past.
            LazyColumn(modifier = GlanceModifier.defaultWeight()) {
                items(day.tasks, itemId = { it.id }) { TaskLine(it) }
            }
        }
        if (day.repeating > 0) RepeatLine(day.repeating, day.tasks.isNotEmpty())
    }
}

@Composable
private fun Header(day: WidgetDay) {
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.Vertical.Top
    ) {
        Column(modifier = GlanceModifier.defaultWeight()) { DayLines(day) }
        // Writing something down should not cost a trip through the app
        // first: the thought arrives before the app does.
        Image(
            provider = ImageProvider(R.drawable.ic_widget_add),
            contentDescription = "Add a task",
            colorFilter = ColorFilter.tint(WidgetPalette.muted),
            modifier = GlanceModifier
                .size(20.dp)
                .clickable(actionStartActivity(AppIntents.newTask(LocalContext.current)))
        )
    }
}

@Composable
private fun DayLines(day: WidgetDay) {
    Text(
        text = day.date,
        style = TextStyle(
            color = WidgetPalette.onSurface,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
    )
    // The one ambient reminder of what you chose. Silent while easing off.
    if (day.focus.isNotEmpty()) {
        Text(
            text = "Focus: " + day.focus.joinToString(", "),
            style = TextStyle(color = WidgetPalette.focus, fontSize = 11.sp),
            maxLines = 1
        )
    }
    if (day.easing) {
        Text(
            text = "Easing off",
            style = TextStyle(color = WidgetPalette.muted, fontSize = 11.sp)
        )
    }
}

@Composable
private fun TaskLine(task: WidgetTask) {
    // Things the day has not reached yet are dimmed rather than hidden: a plan
    // you cannot see at 8:00 is not a plan.
    val title = if (task.reached) WidgetPalette.onSurface else WidgetPalette.muted
    Row(
        modifier = GlanceModifier.fillMaxWidth().padding(vertical = 1.dp),
        verticalAlignment = Alignment.Vertical.CenterVertically
    ) {
        CheckBox(
            checked = false,
            onCheckedChange = actionRunCallback<TickOffAction>(taskParameters(task.id)),
            text = task.title,
            style = TextStyle(color = title, fontSize = 13.sp),
            maxLines = 1,
            colors = CheckboxDefaults.colors(
                checkedColor = WidgetPalette.accent(task.tier),
                uncheckedColor = WidgetPalette.muted
            ),
            modifier = GlanceModifier.defaultWeight()
        )
        task.meta?.let {
            Text(
                text = it,
                style = TextStyle(color = WidgetPalette.accent(task.tier), fontSize = 10.sp),
                maxLines = 1
            )
        }
    }
}

/**
 * The day's repeats, folded into one line.
 *
 * The only number this app puts on a home screen. It says how much is there,
 * never how much is left undone, and it is here to answer one question —
 * whether there is any point tapping — which a row of six routines answered
 * by taking the whole widget.
 */
@Composable
private fun RepeatLine(count: Int, afterAList: Boolean) {
    Text(
        text = (if (afterAList) "and " else "") +
            count + if (count == 1) " repeating task" else " repeating tasks",
        style = TextStyle(color = WidgetPalette.muted, fontSize = 12.sp),
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(top = 5.dp)
            .clickable(actionStartActivity<MainActivity>())
    )
}
