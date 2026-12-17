package com.ashwath.ffl.ui.today

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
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
private const val MILLIS_PER_DAY = 86_400_000L
private const val ALL_WEEK = 0b111_1111

/** Which end of the window a time picker is open for. */
private enum class WindowEnd { START, FINISH }

/** The one setting a chip has opened up, if any. Only ever one at a time. */
private enum class Panel { WHEN, TIME, REPEAT, AREA }

/**
 * Adding a task, and editing one.
 *
 * It is a sheet with two fields and a row of chips because the previous
 * version asked eight questions every time and put Save below all of them.
 * Most tasks are a sentence and nothing else, and typing a sentence should
 * not involve scrolling.
 *
 * Every setting still exists; each one lives on its chip. A chip shows the
 * answer rather than the question, so the row doubles as a summary — you can
 * read the whole task off it without opening anything — and chips that
 * cannot apply are simply absent, which is why a list item shows three and a
 * dated repeat shows five. The row scrolls sideways rather than wrapping, so
 * the sheet is the same height whatever is in it.
 *
 * The row and the send button are pinned: the fields scroll under them and
 * Save never moves.
 */
@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalLayoutApi::class,
    ExperimentalFoundationApi::class
)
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
    var startMinute by remember { mutableStateOf(existing?.task?.startMinuteOfDay) }
    var endMinute by remember { mutableStateOf(existing?.task?.endMinuteOfDay) }
    var repeat by remember { mutableStateOf(existing?.repeat) }
    var remind by remember { mutableStateOf(existing?.task?.remindAtMs != null) }
    var counts by remember { mutableStateOf(existing?.task?.countsTowardDay != false) }
    // Whether the counting chip has been pressed in this sitting. Choosing a
    // repeat turns counting off for you, but only while you have not said
    // otherwise yourself.
    var countsTouched by remember { mutableStateOf(false) }

    var panel by remember { mutableStateOf<Panel?>(null) }
    var pickingDue by remember { mutableStateOf(false) }
    var pickingWindow by remember { mutableStateOf<WindowEnd?>(null) }

    val anchorDay = due?.let { LocalDate.ofEpochDay(it) } ?: LocalDate.now()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val focus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        if (existing == null) runCatching { focus.requestFocus() }
    }

    /** Picking a repeat retires the task from the day's count, once. */
    fun chooseRepeat(spec: RepeatSpec?) {
        repeat = spec
        if (spec != null && existing == null && !countsTouched) counts = false
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
        ) {
            BareField(
                value = title,
                onValueChange = { title = it },
                placeholder = "What needs doing",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.focusRequester(focus)
            )
            BareField(
                value = notes,
                onValueChange = { notes = it },
                placeholder = "Notes",
                style = MaterialTheme.typography.bodyMedium
            )

            when (panel) {
                Panel.WHEN -> WhenPanel(
                    listId = listId,
                    due = due,
                    anytime = anytime,
                    todayEpochDay = todayEpochDay,
                    onJustTheList = { due = null; anytime = false; repeat = null },
                    onDay = { due = it },
                    onAnytime = { due = null; anytime = true; repeat = null },
                    onPickDay = { pickingDue = true }
                )
                Panel.TIME -> TimePanel(
                    startMinute = startMinute,
                    endMinute = endMinute,
                    repeating = repeat != null,
                    remind = remind,
                    onStart = { pickingWindow = WindowEnd.START },
                    onFinish = { pickingWindow = WindowEnd.FINISH },
                    onClear = { startMinute = null; endMinute = null; remind = false },
                    onRemind = { remind = !remind }
                )
                Panel.REPEAT -> RepeatPanel(
                    repeat = repeat,
                    anchorDay = anchorDay,
                    onChoose = ::chooseRepeat
                )
                Panel.AREA -> AreaPanel(
                    areas = areas,
                    areaId = areaId,
                    onChoose = { areaId = it }
                )
                null -> Unit
            }

            if (existing != null) {
                TextButton(onClick = onDelete, modifier = Modifier.padding(top = 4.dp)) {
                    Text(
                        text = if (existing.task.repeats) "Delete the repeat" else "Delete",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                fun open(which: Panel) {
                    panel = if (panel == which) null else which
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Chip(
                        label = whenLabel(listId, due, anytime, todayEpochDay),
                        set = due != null || !anytime,
                        onClick = { open(Panel.WHEN) }
                    )
                    if (due != null) {
                        Chip(
                            label = windowLabel(startMinute, endMinute) ?: "Any time",
                            set = startMinute != null,
                            onClick = { open(Panel.TIME) }
                        )
                    }
                    if (due != null && listId == null) {
                        Chip(
                            label = repeat?.let { shortRepeat(it) } ?: "Repeat",
                            set = repeat != null,
                            onClick = { open(Panel.REPEAT) }
                        )
                    }
                    if (areas.isNotEmpty()) {
                        Chip(
                            label = areas.firstOrNull { it.area.id == areaId }?.area?.name
                                ?: "Area",
                            set = areaId != null,
                            onClick = { open(Panel.AREA) }
                        )
                    }
                    Chip(
                        label = countsLabel(counts, due != null),
                        set = !counts,
                        onClick = { counts = !counts; countsTouched = true }
                    )
                    Spacer(Modifier.width(4.dp))
                }

                FilledIconButton(
                    onClick = {
                        onSave(
                            TaskDraft(
                                title = title,
                                notes = notes.ifBlank { null },
                                areaId = areaId,
                                dueEpochDay = due,
                                remindAtMs = reminderInstant(remind, repeat, due, startMinute),
                                startMinuteOfDay = startMinute,
                                endMinuteOfDay = endMinute,
                                repeat = repeat,
                                remindAtStart = remind && repeat != null && startMinute != null,
                                countsTowardDay = counts,
                                listId = listId,
                                anytime = anytime
                            )
                        )
                    },
                    enabled = title.isNotBlank(),
                    colors = IconButtonDefaults.filledIconButtonColors(),
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .size(44.dp)
                ) {
                    Icon(Icons.Filled.ArrowUpward, contentDescription = "Save")
                }
            }
        }
    }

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
}

/**
 * When a one-off should ring.
 *
 * The reminder now hangs off the task's own start time rather than being a
 * second, unrelated timestamp, which is the whole of why there is no
 * separate reminder chip. It costs the ability to be reminded at 8 about
 * something scheduled for 3; what it buys is never having to set two times
 * to mean one thing.
 *
 * A repeat does not come through here at all — it rings at its start every
 * time it comes round, which `remindAtStart` says far better than any one
 * instant could.
 */
private fun reminderInstant(
    remind: Boolean,
    repeat: RepeatSpec?,
    due: Long?,
    startMinute: Int?
): Long? {
    if (!remind || repeat != null || due == null || startMinute == null) return null
    return LocalDateTime.of(LocalDate.ofEpochDay(due), timeOfDay(startMinute))
        .atZone(ZoneId.systemDefault())
        .toInstant()
        .toEpochMilli()
}

private fun whenLabel(
    listId: Long?,
    due: Long?,
    anytime: Boolean,
    todayEpochDay: Long
): String = when {
    due == todayEpochDay -> "Today"
    due == todayEpochDay + 1 -> "Tomorrow"
    due != null -> LocalDate.ofEpochDay(due).format(ShortDate)
    anytime -> "Anytime"
    listId != null -> "List item"
    else -> "Anytime"
}

private fun shortRepeat(spec: RepeatSpec): String = when (spec.rule) {
    RepeatRule.DAILY -> "Daily"
    RepeatRule.WEEKLY -> "Weekly"
    RepeatRule.MONTHLY -> "Monthly"
}

// The same flag, named for whichever count can actually see it. The digest
// counts a day and needs a date to do it, so for anything undated the only
// count in play is the period review's tally.
private fun countsLabel(counts: Boolean, inADay: Boolean): String = when {
    !counts -> "Not counted"
    inADay -> "Counts today"
    else -> "Counted"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WhenPanel(
    listId: Long?,
    due: Long?,
    anytime: Boolean,
    todayEpochDay: Long,
    onJustTheList: () -> Unit,
    onDay: (Long) -> Unit,
    onAnytime: () -> Unit,
    onPickDay: () -> Unit
) {
    Strip {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (listId != null) {
                // The default for anything in a list, and the state the
                // others are an escape from: in the list, and nowhere else.
                FilterChip(
                    selected = due == null && !anytime,
                    onClick = onJustTheList,
                    label = { Text("Just the list") }
                )
            }
            FilterChip(
                selected = due == todayEpochDay,
                onClick = { onDay(todayEpochDay) },
                label = { Text("Today") }
            )
            FilterChip(
                selected = due == todayEpochDay + 1,
                onClick = { onDay(todayEpochDay + 1) },
                label = { Text("Tomorrow") }
            )
            FilterChip(
                selected = due == null && anytime,
                onClick = onAnytime,
                label = { Text("Anytime") }
            )
            val other = due?.takeIf { it != todayEpochDay && it != todayEpochDay + 1 }
            FilterChip(
                selected = other != null,
                onClick = onPickDay,
                label = {
                    Text(
                        if (other != null) LocalDate.ofEpochDay(other).format(ShortDate)
                        else "Pick a day"
                    )
                }
            )
        }
    }
}

@Composable
private fun TimePanel(
    startMinute: Int?,
    endMinute: Int?,
    repeating: Boolean,
    remind: Boolean,
    onStart: () -> Unit,
    onFinish: () -> Unit,
    onClear: () -> Unit,
    onRemind: () -> Unit
) {
    Strip {
        if (startMinute == null) {
            TextButton(onClick = onStart) { Text("Pick a time") }
            Hint("Without one it simply sits in the day, to be done whenever.")
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onStart, modifier = Modifier.weight(1f)) {
                    Text(clockLabel(startMinute))
                }
                TextButton(onClick = onFinish) {
                    Text(endMinute?.let { "until " + clockLabel(it) } ?: "Add an end")
                }
                TextButton(onClick = onClear) { Text("Clear") }
            }
            FilterChip(
                selected = remind,
                onClick = onRemind,
                label = {
                    Text(
                        if (repeating) "Remind me, each time"
                        else "Remind me at " + clockLabel(startMinute)
                    )
                }
            )
            if (endMinute != null) {
                Hint(
                    "After " + clockLabel(endMinute) + ", this drops out of " +
                        if (repeating) "today and comes back on its next day."
                        else "the way, but stays in the day."
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RepeatPanel(
    repeat: RepeatSpec?,
    anchorDay: LocalDate,
    onChoose: (RepeatSpec?) -> Unit
) {
    Strip {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = repeat == null,
                onClick = { onChoose(null) },
                label = { Text("Doesn't repeat") }
            )
            FilterChip(
                selected = repeat?.rule == RepeatRule.DAILY,
                onClick = { onChoose(RepeatSpec(RepeatRule.DAILY)) },
                label = { Text("Daily") }
            )
            FilterChip(
                selected = repeat?.rule == RepeatRule.WEEKLY,
                onClick = {
                    onChoose(
                        RepeatSpec(
                            rule = RepeatRule.WEEKLY,
                            weekdays = 1 shl (anchorDay.dayOfWeek.value - 1)
                        )
                    )
                },
                label = { Text("Weekly") }
            )
            FilterChip(
                selected = repeat?.rule == RepeatRule.MONTHLY,
                onClick = {
                    onChoose(
                        RepeatSpec(
                            rule = RepeatRule.MONTHLY,
                            dayOfMonth = anchorDay.dayOfMonth
                        )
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
                            onChoose(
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
        repeat?.let { Hint(repeatLabel(it)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AreaPanel(
    areas: List<AreaAssignment>,
    areaId: Long?,
    onChoose: (Long?) -> Unit
) {
    Strip {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = areaId == null,
                onClick = { onChoose(null) },
                label = { Text("None") }
            )
            areas.forEach { assignment ->
                FilterChip(
                    selected = areaId == assignment.area.id,
                    onClick = { onChoose(assignment.area.id) },
                    label = { Text(assignment.area.name) }
                )
            }
        }
    }
}

/** The strip a chip opens into, between the fields and the chip row. */
@Composable
private fun Strip(content: @Composable () -> Unit) {
    Column(modifier = Modifier.padding(top = 8.dp)) { content() }
}

/**
 * A chip in the pinned row.
 *
 * [set] is "you have changed this from its default", not "this is on" — it
 * is what lets the row be read as a summary rather than a row of buttons.
 */
@Composable
private fun Chip(label: String, set: Boolean, onClick: () -> Unit) {
    FilterChip(selected = set, onClick = onClick, label = { Text(label) })
}

/**
 * A text field with no box around it.
 *
 * Two outlined fields stacked in a sheet read as a form. The sheet is the
 * container; the fields inside it do not each need one of their own.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BareField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    style: androidx.compose.ui.text.TextStyle,
    modifier: Modifier = Modifier
) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder, style = style) },
        textStyle = style,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            disabledContainerColor = Color.Transparent,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
            cursorColor = LocalTextSelectionColors.current.handleColor
        ),
        modifier = modifier.fillMaxWidth()
    )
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
        text = { Box { TimePicker(state = state) } },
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
private fun Hint(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp)
    )
}
