package com.ashwath.ffl.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ashwath.ffl.data.model.AreaAssignment
import com.ashwath.ffl.data.model.RepeatRule
import com.ashwath.ffl.data.model.RepeatSpec
import com.ashwath.ffl.data.model.TaskDraft
import com.ashwath.ffl.data.model.TaskWithArea
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

sealed interface TaskEditorTarget {
    data object New : TaskEditorTarget
    data class Existing(val task: TaskWithArea) : TaskEditorTarget
}

private val ShortDate: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM")
private val ReminderStamp: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM, h:mm a")
private const val MILLIS_PER_DAY = 86_400_000L
private const val ALL_WEEK = 0b111_1111

/** Which end of the window a time picker is open for. */
private enum class WindowEnd { START, FINISH }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TaskEditorDialog(
    target: TaskEditorTarget,
    areas: List<AreaAssignment>,
    onDismiss: () -> Unit,
    onSave: (TaskDraft) -> Unit,
    onDelete: () -> Unit,
    /**
     * The list this editor was opened inside, if it was.
     *
     * It changes two things. A new task starts in no when-bucket at all,
     * which is what a list is for, and the repeat controls go away: a repeat
     * is something the day brings round rather than a body of work to get
     * through, and a daily one would put a row in its list for every day of
     * its life.
     */
    openedInList: Long? = null
) {
    val existing = (target as? TaskEditorTarget.Existing)?.task
    val todayEpochDay = LocalDate.now().toEpochDay()
    // Carried through whether or not this editor shows anything about it, so
    // that editing a list task from the day does not quietly orphan it.
    val listId = existing?.task?.listId ?: openedInList

    var title by remember { mutableStateOf(existing?.task?.title.orEmpty()) }
    var notes by remember { mutableStateOf(existing?.task?.notes.orEmpty()) }
    var areaId by remember { mutableStateOf(existing?.task?.areaId) }
    var due by remember {
        mutableStateOf(
            when {
                existing != null -> existing.task.dueEpochDay
                // Something written into a list belongs to the list until
                // you say otherwise. Defaulting it to today would put the
                // whole project in the day, one item at a time.
                listId != null -> null
                else -> todayEpochDay
            }
        )
    }
    var anytime by remember {
        mutableStateOf(
            when {
                existing != null -> existing.task.anytime
                else -> listId == null
            }
        )
    }
    var remindAt by remember { mutableStateOf(existing?.task?.remindAtMs) }
    var startMinute by remember { mutableStateOf(existing?.task?.startMinuteOfDay) }
    var endMinute by remember { mutableStateOf(existing?.task?.endMinuteOfDay) }
    var repeat by remember { mutableStateOf(existing?.repeat) }
    var remindAtStart by remember {
        mutableStateOf(existing?.repeat != null && existing?.task?.remindAtMs != null)
    }
    var counts by remember { mutableStateOf(existing?.task?.countsTowardDay != false) }

    var pickingDue by remember { mutableStateOf(false) }
    var pickingWindow by remember { mutableStateOf<WindowEnd?>(null) }
    var pickingReminderDay by remember { mutableStateOf(false) }
    var reminderDay by remember { mutableStateOf<LocalDate?>(null) }

    val anchorDay = due?.let { LocalDate.ofEpochDay(it) } ?: LocalDate.now()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "New task" else "Task") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("What needs doing") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                )

                Label("When")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (listId != null) {
                        // The default for anything in a list, and the state
                        // the other three are an escape from: in the list,
                        // and nowhere else.
                        FilterChip(
                            selected = due == null && !anytime,
                            onClick = {
                                due = null
                                anytime = false
                                repeat = null
                            },
                            label = { Text("Just the list") }
                        )
                    }
                    FilterChip(
                        selected = due == todayEpochDay,
                        onClick = { due = todayEpochDay },
                        label = { Text("Today") }
                    )
                    FilterChip(
                        selected = due == todayEpochDay + 1,
                        onClick = { due = todayEpochDay + 1 },
                        label = { Text("Tomorrow") }
                    )
                    FilterChip(
                        selected = due == null && anytime,
                        onClick = {
                            due = null
                            anytime = true
                            // Nothing to repeat from, and no day for a window
                            // to sit in.
                            repeat = null
                        },
                        label = { Text("Anytime") }
                    )
                }
                TextButton(onClick = { pickingDue = true }) {
                    val other = due?.takeIf { it != todayEpochDay && it != todayEpochDay + 1 }
                    Text(
                        if (other != null) LocalDate.ofEpochDay(other).format(ShortDate)
                        else "Pick a day"
                    )
                }

                Label("Time of day")
                val start = startMinute
                if (start == null) {
                    TextButton(onClick = { pickingWindow = WindowEnd.START }) {
                        Text("Any time of day")
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            onClick = { pickingWindow = WindowEnd.START },
                            modifier = Modifier.weight(1f)
                        ) { Text(clockLabel(start)) }
                        TextButton(onClick = { pickingWindow = WindowEnd.FINISH }) {
                            Text(endMinute?.let { "until " + clockLabel(it) } ?: "Add an end")
                        }
                        TextButton(onClick = {
                            startMinute = null
                            endMinute = null
                            remindAtStart = false
                        }) { Text("Clear") }
                    }
                    if (endMinute != null) {
                        Hint(
                            "After " + clockLabel(endMinute!!) + ", this drops out of " +
                                if (repeat != null) {
                                    "today and comes back on its next day."
                                } else {
                                    "the way, but stays in the day."
                                }
                        )
                    }
                }

                // A repeat needs a day to count from, so it only appears once
                // the task has one — and never inside a list, where every
                // day of it would be another row in the list.
                if (due != null && listId == null) {
                    Label("Repeat")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = repeat == null,
                            onClick = { repeat = null },
                            label = { Text("Doesn't repeat") }
                        )
                        FilterChip(
                            selected = repeat?.rule == RepeatRule.DAILY,
                            onClick = { repeat = RepeatSpec(RepeatRule.DAILY) },
                            label = { Text("Daily") }
                        )
                        FilterChip(
                            selected = repeat?.rule == RepeatRule.WEEKLY,
                            onClick = {
                                repeat = RepeatSpec(
                                    rule = RepeatRule.WEEKLY,
                                    weekdays = 1 shl (anchorDay.dayOfWeek.value - 1)
                                )
                            },
                            label = { Text("Weekly") }
                        )
                        FilterChip(
                            selected = repeat?.rule == RepeatRule.MONTHLY,
                            onClick = {
                                repeat = RepeatSpec(
                                    rule = RepeatRule.MONTHLY,
                                    dayOfMonth = anchorDay.dayOfMonth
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
                                        // Never leave it with no day at all —
                                        // a weekly repeat that never comes
                                        // round is just a disappearance.
                                        repeat = weekly.copy(
                                            weekdays = if (next == 0) ALL_WEEK else next
                                        )
                                    },
                                    label = {
                                        Text(
                                            day.getDisplayName(
                                                TextStyle.NARROW, Locale.getDefault()
                                            )
                                        )
                                    }
                                )
                            }
                        }
                    }
                    repeat?.let { Hint(repeatLabel(it)) }
                }

                Label("Remind me")
                val currentRepeat = repeat
                if (currentRepeat != null) {
                    // An instant would only ever be right once. A repeat rings
                    // at its own start, every time it comes round.
                    if (startMinute != null) {
                        FilterChip(
                            selected = remindAtStart,
                            onClick = { remindAtStart = !remindAtStart },
                            label = { Text("At " + clockLabel(startMinute!!) + ", each time") }
                        )
                    } else {
                        Hint("Give it a time of day and it can remind you then.")
                    }
                } else {
                    val currentReminder = remindAt
                    if (currentReminder == null) {
                        TextButton(onClick = { pickingReminderDay = true }) {
                            Text("Set a reminder")
                        }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(
                                onClick = { pickingReminderDay = true },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    Instant.ofEpochMilli(currentReminder)
                                        .atZone(ZoneId.systemDefault())
                                        .format(ReminderStamp)
                                )
                            }
                            TextButton(onClick = { remindAt = null }) { Text("Clear") }
                        }
                    }
                }

                // The same flag, named for whichever count can actually see
                // it. The digest counts a day and needs a date to do it, so
                // for anything undated — in a list, or in Anytime — the only
                // count in play is the period review's tally. Calling that
                // "today" is a sentence about nothing.
                val inADay = due != null
                Label(if (inADay) "The day's count" else "Counting")
                FilterChip(
                    selected = counts,
                    onClick = { counts = !counts },
                    label = {
                        Text(
                            when {
                                !counts -> "Not counted"
                                inADay -> "Counts toward today"
                                else -> "Counted as progress"
                            }
                        )
                    }
                )
                if (!counts) {
                    Hint(
                        if (inADay) {
                            "Still in the day — it just stops adding to the number " +
                                "the digest reports. For the baseline you keep anyway."
                        } else {
                            "Still here — it just stays out of the tally the period " +
                                "review shows. For the baseline you keep anyway."
                        }
                    )
                }

                if (areas.isNotEmpty()) {
                    Label("Area")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = areaId == null,
                            onClick = { areaId = null },
                            label = { Text("None") }
                        )
                        areas.forEach { assignment ->
                            FilterChip(
                                selected = areaId == assignment.area.id,
                                onClick = { areaId = assignment.area.id },
                                label = { Text(assignment.area.name) }
                            )
                        }
                    }
                }

                if (existing != null) {
                    TextButton(onClick = onDelete, modifier = Modifier.padding(top = 8.dp)) {
                        Text(
                            text = if (existing.task.repeats) "Delete the repeat" else "Delete",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        TaskDraft(
                            title = title,
                            notes = notes.ifBlank { null },
                            areaId = areaId,
                            dueEpochDay = due,
                            remindAtMs = remindAt,
                            startMinuteOfDay = startMinute,
                            endMinuteOfDay = endMinute,
                            repeat = repeat,
                            remindAtStart = remindAtStart,
                            countsTowardDay = counts,
                            listId = listId,
                            anytime = anytime
                        )
                    )
                },
                enabled = title.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )

    if (pickingDue) {
        DayPicker(
            initialEpochDay = due ?: todayEpochDay,
            onDismiss = { pickingDue = false },
            onPicked = { due = it.toEpochDay(); pickingDue = false }
        )
    }

    pickingWindow?.let { which ->
        val initial = when (which) {
            WindowEnd.START -> startMinute ?: 8 * 60
            WindowEnd.FINISH -> endMinute ?: ((startMinute ?: 8 * 60) + 30)
        }
        TimeOfDayPicker(
            label = if (which == WindowEnd.START) "Starts at" else "Ends at",
            initialMinute = initial,
            onDismiss = { pickingWindow = null },
            onPicked = { minute ->
                when (which) {
                    WindowEnd.START -> {
                        startMinute = minute
                        // Dragging the start past the end would leave a window
                        // that closes before it opens.
                        endMinute = endMinute?.takeIf { it > minute }
                    }
                    WindowEnd.FINISH -> endMinute = minute.takeIf { it > (startMinute ?: 0) }
                }
                pickingWindow = null
            }
        )
    }

    // A one-off reminder is a day then a time, picked in that order.
    if (pickingReminderDay) {
        DayPicker(
            initialEpochDay = remindAt
                ?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate() }
                ?.toEpochDay()
                ?: due
                ?: todayEpochDay,
            onDismiss = { pickingReminderDay = false },
            onPicked = { reminderDay = it; pickingReminderDay = false }
        )
    }

    val pendingDay = reminderDay
    if (pendingDay != null) {
        val existingTime = remindAt
            ?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalTime() }
        TimeOfDayPicker(
            label = "Reminder time",
            initialMinute = existingTime?.let { minuteOfDay(it) } ?: (9 * 60),
            onDismiss = { reminderDay = null },
            onPicked = { minute ->
                remindAt = LocalDateTime.of(pendingDay, timeOfDay(minute))
                    .atZone(ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli()
                reminderDay = null
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeOfDayPicker(
    label: String,
    initialMinute: Int,
    onDismiss: () -> Unit,
    onPicked: (Int) -> Unit
) {
    val state = rememberTimePickerState(
        initialHour = initialMinute / 60,
        initialMinute = initialMinute % 60,
        is24Hour = false
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(label) },
        text = { TimePicker(state = state) },
        confirmButton = {
            TextButton(onClick = {
                onPicked(minuteOfDay(LocalTime.of(state.hour, state.minute)))
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DayPicker(
    initialEpochDay: Long,
    onDismiss: () -> Unit,
    onPicked: (LocalDate) -> Unit
) {
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initialEpochDay * MILLIS_PER_DAY
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { millis ->
                    onPicked(
                        Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                    )
                } ?: onDismiss()
            }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    ) {
        DatePicker(state = state)
    }
}

@Composable
private fun Label(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 16.dp, bottom = 6.dp)
    )
}

@Composable
private fun Hint(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp)
    )
}
