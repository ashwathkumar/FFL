package com.ashwath.ffl.ui.today

import com.ashwath.ffl.data.model.RepeatRule
import com.ashwath.ffl.data.model.RepeatSpec
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val Clock: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a")
private val ClockBare: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm")
private const val NOON = 12 * 60

fun minuteOfDay(time: LocalTime): Int = time.hour * 60 + time.minute

fun timeOfDay(minute: Int): LocalTime = LocalTime.of(minute / 60, minute % 60)

fun clockLabel(minute: Int): String = timeOfDay(minute).format(Clock)

/**
 * "8:30–9:00 AM" for a window, "from 8:30 AM" for one with no end.
 *
 * The opening time drops its AM or PM when the closing time shares it — the
 * row is a glance, not a timetable.
 */
fun windowLabel(start: Int?, end: Int?): String? {
    if (start == null) return null
    if (end == null) return "from " + clockLabel(start)
    val sameHalf = (start < NOON) == (end < NOON)
    val opening = if (sameHalf) timeOfDay(start).format(ClockBare) else clockLabel(start)
    return opening + "–" + clockLabel(end)
}

/** "Every day", "Mon, Wed, Fri", "The 14th" — what the repeat says out loud. */
fun repeatLabel(spec: RepeatSpec): String = when (spec.rule) {
    RepeatRule.DAILY -> "Every day"
    RepeatRule.WEEKLY -> DayOfWeek.entries
        .filter { spec.weekdays and (1 shl (it.value - 1)) != 0 }
        .joinToString(", ") { it.getDisplayName(TextStyle.SHORT, Locale.getDefault()) }
        .ifBlank { "Weekly" }
    RepeatRule.MONTHLY -> "Monthly on the " + ordinal(spec.dayOfMonth)
}

private fun ordinal(day: Int): String {
    val suffix = when {
        day % 100 in 11..13 -> "th"
        day % 10 == 1 -> "st"
        day % 10 == 2 -> "nd"
        day % 10 == 3 -> "rd"
        else -> "th"
    }
    return day.toString() + suffix
}
