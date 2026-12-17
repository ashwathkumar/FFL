package com.ashwath.ffl.ui.today

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AllInclusive
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.Weekend
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ashwath.ffl.data.model.RepeatRule
import com.ashwath.ffl.data.model.RepeatSpec
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields
import java.util.Locale

private val MonthTitle: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM yyyy")
private val WeekdayShort: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE")
private const val ALL_WEEK = 0b111_1111

/**
 * Everything about when, in one place.
 *
 * The day is the container and the rest hangs off it, which is the right way
 * round: a time of day and a repeat are both answers to "when", and asking
 * them as three separate questions was why the chip row kept growing. With
 * them folded in, the row is three chips whatever the task turns out to be.
 *
 * It takes the sheet over rather than opening underneath the fields, because
 * a month will not fit in a strip. The keyboard goes away while it is up;
 * the two text fields come back when you are done.
 */
@Composable
fun WhenSheet(
    listId: Long?,
    due: Long?,
    anytime: Boolean,
    startMinute: Int?,
    endMinute: Int?,
    remind: Boolean,
    leadMinutes: Int,
    repeat: RepeatSpec?,
    month: YearMonth,
    busyDays: Set<Long>,
    showRepeatOptions: Boolean,
    onJustTheList: () -> Unit,
    onDay: (Long) -> Unit,
    onAnytime: () -> Unit,
    onMonth: (YearMonth) -> Unit,
    onAddTime: () -> Unit,
    onEndTime: () -> Unit,
    onClearTime: () -> Unit,
    onRemind: () -> Unit,
    onLead: (Int) -> Unit,
    onCustomLead: () -> Unit,
    onToggleRepeatOptions: () -> Unit,
    onRepeat: (RepeatSpec?) -> Unit
) {
    val today = LocalDate.now()

    if (listId != null) {
        // The state the rest are an escape from: in the list, and nowhere
        // else. It is first because it is where a list item starts.
        QuickRow(
            icon = Icons.Outlined.Checklist,
            label = "Just the list",
            selected = due == null && !anytime,
            onClick = onJustTheList
        )
    }
    QuickRow(
        icon = Icons.Outlined.Today,
        label = "Today",
        trailing = today.format(WeekdayShort),
        selected = due == today.toEpochDay(),
        onClick = { onDay(today.toEpochDay()) }
    )
    QuickRow(
        icon = Icons.Outlined.WbSunny,
        label = "Tomorrow",
        trailing = today.plusDays(1).format(WeekdayShort),
        selected = due == today.toEpochDay() + 1,
        onClick = { onDay(today.toEpochDay() + 1) }
    )
    val weekend = today.with(TemporalAdjusters.next(DayOfWeek.SATURDAY))
    QuickRow(
        icon = Icons.Outlined.Weekend,
        label = "This weekend",
        trailing = weekend.format(WeekdayShort),
        selected = due == weekend.toEpochDay(),
        onClick = { onDay(weekend.toEpochDay()) }
    )
    QuickRow(
        icon = Icons.Outlined.AllInclusive,
        label = "Anytime",
        selected = due == null && anytime,
        onClick = onAnytime
    )

    MonthGrid(
        month = month,
        selected = due?.let { LocalDate.ofEpochDay(it) },
        today = today,
        busyDays = busyDays,
        onPick = { onDay(it.toEpochDay()) },
        onMonth = onMonth
    )

    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

    // Only once there is a day for them to hang off. A time of day with no
    // day is a time that never arrives, and a repeat needs something to
    // count from.
    if (due != null) {
        if (startMinute == null) {
            QuickRow(
                icon = Icons.Outlined.Schedule,
                label = "Add time",
                muted = true,
                onClick = onAddTime
            )
        } else {
            QuickRow(
                icon = Icons.Outlined.Schedule,
                label = clockLabel(startMinute),
                trailing = endMinute?.let { "until " + clockLabel(it) } ?: "Add an end",
                onTrailing = onEndTime,
                onClear = onClearTime,
                onClick = onAddTime
            )
            Column(modifier = Modifier.padding(start = 36.dp, bottom = 4.dp)) {
                FilterChip(
                    selected = remind,
                    onClick = onRemind,
                    label = { Text("Remind me") }
                )
                // The lead is the only thing that makes a reminder different
                // from the task's own time, so it only exists once you have
                // asked for one.
                if (remind) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 6.dp)
                    ) {
                        listOf(0, 15, 30, 60).forEach { lead ->
                            FilterChip(
                                selected = leadMinutes == lead,
                                onClick = { onLead(lead) },
                                label = { Text(leadLabel(lead)) }
                            )
                        }
                        FilterChip(
                            selected = leadMinutes !in listOf(0, 15, 30, 60),
                            onClick = onCustomLead,
                            label = {
                                Text(
                                    if (leadMinutes in listOf(0, 15, 30, 60)) "Custom"
                                    else leadLabel(leadMinutes)
                                )
                            }
                        )
                    }
                    Hint(ringLine(startMinute, leadMinutes, repeat != null))
                }
            }
            if (endMinute != null) {
                Hint(
                    text = "After " + clockLabel(endMinute) + ", this drops out of " +
                        if (repeat != null) "today and comes back on its next day."
                        else "the way, but stays in the day.",
                    modifier = Modifier.padding(start = 36.dp)
                )
            }
        }

        // Never inside a list, where every day of a daily repeat would be
        // another row in the list.
        if (listId == null) {
            QuickRow(
                icon = Icons.Outlined.Repeat,
                label = repeat?.let { repeatLabel(it) } ?: "Repeat",
                muted = repeat == null,
                onClear = if (repeat != null) ({ onRepeat(null) }) else null,
                onClick = onToggleRepeatOptions
            )
            if (showRepeatOptions) RepeatOptions(repeat, due, onRepeat)
        }
    }

    Spacer(Modifier.size(8.dp))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RepeatOptions(repeat: RepeatSpec?, due: Long, onRepeat: (RepeatSpec?) -> Unit) {
    val anchor = LocalDate.ofEpochDay(due)
    Column(modifier = Modifier.padding(start = 36.dp, bottom = 8.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = repeat == null,
                onClick = { onRepeat(null) },
                label = { Text("Doesn't repeat") }
            )
            FilterChip(
                selected = repeat?.rule == RepeatRule.DAILY,
                onClick = { onRepeat(RepeatSpec(RepeatRule.DAILY)) },
                label = { Text("Daily") }
            )
            FilterChip(
                selected = repeat?.rule == RepeatRule.WEEKLY,
                onClick = {
                    onRepeat(
                        RepeatSpec(
                            rule = RepeatRule.WEEKLY,
                            weekdays = 1 shl (anchor.dayOfWeek.value - 1)
                        )
                    )
                },
                label = { Text("Weekly") }
            )
            FilterChip(
                selected = repeat?.rule == RepeatRule.MONTHLY,
                onClick = {
                    onRepeat(
                        RepeatSpec(rule = RepeatRule.MONTHLY, dayOfMonth = anchor.dayOfMonth)
                    )
                },
                label = { Text("Monthly") }
            )
        }
        val weekly = repeat?.takeIf { it.rule == RepeatRule.WEEKLY }
        if (weekly != null) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(top = 8.dp)
            ) {
                DayOfWeek.entries.forEach { day ->
                    val bit = 1 shl (day.value - 1)
                    FilterChip(
                        selected = weekly.weekdays and bit != 0,
                        onClick = {
                            val next = weekly.weekdays xor bit
                            // Never leave it with no day at all — a weekly
                            // repeat that never comes round is just a
                            // disappearance.
                            onRepeat(
                                weekly.copy(weekdays = if (next == 0) ALL_WEEK else next)
                            )
                        },
                        label = {
                            Text(day.getDisplayName(TextStyle.NARROW, Locale.getDefault()))
                        }
                    )
                }
            }
        }
    }
}

/**
 * One line of the sheet: an icon, what it says, and sometimes a second tap
 * target on the right.
 */
@Composable
private fun QuickRow(
    icon: ImageVector,
    label: String,
    selected: Boolean = false,
    muted: Boolean = false,
    trailing: String? = null,
    onTrailing: (() -> Unit)? = null,
    onClear: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (muted) MaterialTheme.colorScheme.onSurfaceVariant else accent,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (selected) FontWeight.Medium else null,
            color = when {
                selected -> accent
                muted -> MaterialTheme.colorScheme.onSurfaceVariant
                else -> MaterialTheme.colorScheme.onSurface
            },
            modifier = Modifier
                .weight(1f)
                .padding(start = 16.dp)
        )
        if (trailing != null) {
            Text(
                text = trailing,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = if (onTrailing != null) {
                    Modifier
                        .clickable(onClick = onTrailing)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                } else {
                    Modifier
                }
            )
        }
        if (onClear != null) {
            TextButton(onClick = onClear) { Text("Clear") }
        }
    }
}

/**
 * A month, drawn here rather than borrowed.
 *
 * Material's date picker brings its own header, year list and mode toggle,
 * which read as another app inside this sheet and leave nowhere to put the
 * dots.
 */
@Composable
private fun MonthGrid(
    month: YearMonth,
    selected: LocalDate?,
    today: LocalDate,
    busyDays: Set<Long>,
    onPick: (LocalDate) -> Unit,
    onMonth: (YearMonth) -> Unit
) {
    val firstDay = WeekFields.of(Locale.getDefault()).firstDayOfWeek
    val lead = ((month.atDay(1).dayOfWeek.value - firstDay.value) + 7) % 7
    val days = month.lengthOfMonth()

    Column(modifier = Modifier.padding(top = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = month.format(MonthTitle),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.Outlined.ChevronLeft,
                contentDescription = "Previous month",
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { onMonth(month.minusMonths(1)) }
                    .padding(8.dp)
            )
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = "Next month",
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { onMonth(month.plusMonths(1)) }
                    .padding(8.dp)
            )
        }

        Row(modifier = Modifier.fillMaxWidth()) {
            (0..6).forEach { offset ->
                val day = firstDay.plus(offset.toLong())
                Text(
                    text = day.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        var cell = 0
        while (cell < lead + days) {
            Row(modifier = Modifier.fillMaxWidth()) {
                (0..6).forEach { column ->
                    val index = cell + column
                    val dayOfMonth = index - lead + 1
                    if (index < lead || dayOfMonth > days) {
                        Spacer(Modifier.weight(1f))
                    } else {
                        val date = month.atDay(dayOfMonth)
                        DayCell(
                            date = date,
                            isSelected = date == selected,
                            isToday = date == today,
                            isBusy = date.toEpochDay() in busyDays,
                            onClick = { onPick(date) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            cell += 7
        }
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    isSelected: Boolean,
    isToday: Boolean,
    isBusy: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier.padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .then(
                    when {
                        isSelected -> Modifier.background(scheme.primary)
                        isToday -> Modifier.border(1.dp, scheme.primary, CircleShape)
                        else -> Modifier
                    }
                )
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = date.dayOfMonth.toString(),
                style = MaterialTheme.typography.bodyMedium,
                color = if (isSelected) scheme.onPrimary else scheme.onSurface
            )
        }
        // Presence only. A day with nothing on it gets nothing, not a zero.
        Box(
            modifier = Modifier
                .padding(top = 1.dp)
                .size(4.dp)
                .clip(CircleShape)
                .then(
                    if (isBusy && !isSelected) {
                        Modifier.background(scheme.onSurfaceVariant)
                    } else {
                        Modifier
                    }
                )
        )
    }
}

@Composable
internal fun Hint(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(top = 4.dp, bottom = 4.dp)
    )
}

/** "15 min before", and the two ends of the scale said in plain words. */
internal fun leadLabel(minutes: Int): String = when {
    minutes <= 0 -> "On time"
    minutes % 1440 == 0 -> countOf(minutes / 1440, "day")
    minutes % 60 == 0 -> countOf(minutes / 60, "hour")
    else -> "$minutes min before"
}

private fun countOf(n: Int, unit: String): String =
    if (n == 1) "1 $unit before" else "$n ${unit}s before"

/**
 * When it will actually ring, said out loud.
 *
 * A lead can reach back past midnight — half an hour before something at
 * 00:10 is yesterday — and a clock time alone would be a lie on those days,
 * so the line says which day it lands on.
 */
private fun ringLine(startMinute: Int, leadMinutes: Int, repeating: Boolean): String {
    val raw = startMinute - leadMinutes
    val wrapped = ((raw % 1440) + 1440) % 1440
    val daysBack = if (raw < 0) ((-raw + 1439) / 1440) else 0
    val day = when (daysBack) {
        0 -> ""
        1 -> ", the day before"
        else -> ", $daysBack days before"
    }
    val each = if (repeating) ", every time it comes round" else ""
    return "Rings at " + clockLabel(wrapped) + day + each + "."
}

/**
 * The panel's title and its way out, kept out of the scrolling part.
 *
 * Done has to be reachable from wherever you happen to be in the panel. It
 * used to sit at the top of the scroll, which meant finishing a task ended
 * with a long drag back up — and a drag that overshoots the top of a bottom
 * sheet is a drag on the sheet itself.
 */
@Composable
fun WhenHeader(onDone: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "When",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f)
        )
        TextButton(onClick = onDone) { Text("Done") }
    }
}
