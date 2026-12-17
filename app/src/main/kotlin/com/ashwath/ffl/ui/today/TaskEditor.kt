package com.ashwath.ffl.ui.today

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TimePicker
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ashwath.ffl.data.model.AreaAssignment
import com.ashwath.ffl.data.model.RepeatRule
import com.ashwath.ffl.data.model.RepeatSpec
import com.ashwath.ffl.data.model.TaskDraft
import com.ashwath.ffl.data.model.TaskWithArea
import com.ashwath.ffl.viewmodel.DayMarksViewModel
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter

sealed interface TaskEditorTarget {
    data object New : TaskEditorTarget
    data class Existing(val task: TaskWithArea) : TaskEditorTarget
}

private val ShortDate: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM")

/** Which end of the window a time picker is open for. */
private enum class WindowEnd { START, FINISH }

/** The one setting a chip has opened up, if any. Only ever one at a time. */
private enum class Panel { WHEN, AREA }

/**
 * Adding a task, and editing one.
 *
 * It is a sheet with two fields and a row of chips because the previous
 * version asked eight questions every time and put Save below all of them.
 * Most tasks are a sentence and nothing else, and typing a sentence should
 * not involve scrolling.
 *
 * The row is three chips and stays three: when, area, and whether it counts.
 * Everything else about *when* — the time of day, the repeat, the reminder —
 * lives inside the first of them, because all three are answers to the same
 * question and asking them separately is what made the row grow. A chip
 * shows its answer rather than its question, so the row reads as a summary
 * of the task, and it is tinted only once you have changed it.
 *
 * The row and the send button are pinned: the fields scroll under them and
 * Save never moves.
 */
@OptIn(ExperimentalMaterial3Api::class)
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
    openedInList: Long? = null,
    marks: DayMarksViewModel = hiltViewModel()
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
    // Read back off the stored instant rather than kept beside it: the
    // reminder and the start are already both on the task, and a third
    // number that could disagree with them is a bug waiting to happen.
    var leadMinutes by remember { mutableStateOf(leadOf(existing)) }
    var counts by remember { mutableStateOf(existing?.task?.countsTowardDay != false) }
    // Whether the counting chip has been pressed in this sitting. Choosing a
    // repeat turns counting off for you, but only while you have not said
    // otherwise yourself.
    var countsTouched by remember { mutableStateOf(false) }

    var panel by remember { mutableStateOf<Panel?>(null) }
    var pickingWindow by remember { mutableStateOf<WindowEnd?>(null) }
    var pickingLead by remember { mutableStateOf(false) }
    var month by remember {
        mutableStateOf(YearMonth.from(due?.let { LocalDate.ofEpochDay(it) } ?: LocalDate.now()))
    }
    var showRepeatOptions by remember { mutableStateOf(existing?.repeat != null) }

    val busyDays by marks.busyDays.collectAsStateWithLifecycle()
    // While the When panel is up, a drag that runs past the top of its
    // scroll must not take the sheet with it: the whole half-written task
    // would go with it, and reaching for Done is exactly the gesture that
    // does it. Done and the back gesture still close the panel.
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { it != SheetValue.Hidden || panel != Panel.WHEN }
    )
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current

    LaunchedEffect(Unit) {
        if (existing == null) runCatching { focus.requestFocus() }
    }

    /** Picking a repeat retires the task from the day's count, once. */
    fun chooseRepeat(spec: RepeatSpec?) {
        repeat = spec
        if (spec != null && existing == null && !countsTouched) counts = false
    }

    /** Nothing in a day means nothing to put a window or a repeat inside. */
    fun leaveTheDay(toAnytime: Boolean) {
        due = null
        anytime = toAnytime
        repeat = null
        startMinute = null
        endMinute = null
        remind = false
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        // Inside the sheet, so it is registered against the sheet's own
        // dispatcher and runs before the one that would close it. Back
        // belongs to the panel while a panel is open: leaving the panel is
        // what you meant, not throwing the half-written task away.
        BackHandler(enabled = panel != null) { panel = null }

        Column(
            modifier = Modifier
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
        ) {
            if (panel == Panel.WHEN) {
                // Outside the scroll, so finishing never means dragging all
                // the way back to the top.
                WhenHeader(onDone = { panel = null })
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                ) {
                    WhenSheet(
                        listId = listId,
                        due = due,
                        anytime = anytime,
                        startMinute = startMinute,
                        endMinute = endMinute,
                        remind = remind,
                        leadMinutes = leadMinutes,
                        repeat = repeat,
                        month = month,
                        busyDays = busyDays,
                        showRepeatOptions = showRepeatOptions,
                        onJustTheList = { leaveTheDay(toAnytime = false) },
                        onDay = { due = it; anytime = false },
                        onAnytime = { leaveTheDay(toAnytime = true) },
                        onMonth = { month = it },
                        onAddTime = { pickingWindow = WindowEnd.START },
                        onEndTime = { pickingWindow = WindowEnd.FINISH },
                        onClearTime = {
                            startMinute = null
                            endMinute = null
                            remind = false
                        },
                        onRemind = { remind = !remind },
                        onLead = { leadMinutes = it },
                        onCustomLead = { pickingLead = true },
                        onToggleRepeatOptions = { showRepeatOptions = !showRepeatOptions },
                        onRepeat = ::chooseRepeat
                    )
                }
                return@Column
            }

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

            if (panel == Panel.AREA) {
                AreaPanel(areas = areas, areaId = areaId, onChoose = { areaId = it })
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
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Chip(
                        label = whenChipLabel(
                            listId, due, anytime, todayEpochDay, startMinute, repeat
                        ),
                        set = due != null || !anytime,
                        onClick = {
                            // The month opens where the task already is, not
                            // where it was left last time.
                            month = YearMonth.from(
                                due?.let { LocalDate.ofEpochDay(it) } ?: LocalDate.now()
                            )
                            focusManager.clearFocus()
                            panel = Panel.WHEN
                        }
                    )
                    if (areas.isNotEmpty()) {
                        Chip(
                            label = areas.firstOrNull { it.area.id == areaId }?.area?.name
                                ?: "Area",
                            set = areaId != null,
                            onClick = {
                                panel = if (panel == Panel.AREA) null else Panel.AREA
                            }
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
                                remindAtMs = reminderInstant(
                                    remind, repeat, due, startMinute, leadMinutes
                                ),
                                startMinuteOfDay = startMinute,
                                endMinuteOfDay = endMinute,
                                repeat = repeat,
                                remindAtStart = remind && repeat != null && startMinute != null,
                                remindLeadMinutes = leadMinutes,
                                countsTowardDay = counts,
                                listId = listId,
                                anytime = anytime
                            )
                        )
                    },
                    enabled = title.isNotBlank(),
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .size(44.dp)
                ) {
                    Icon(Icons.Filled.ArrowUpward, contentDescription = "Save")
                }
            }
        }
    }

    if (pickingLead) {
        CustomLeadDialog(
            initial = leadMinutes,
            onDismiss = { pickingLead = false },
            onPicked = { leadMinutes = it; pickingLead = false }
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

private enum class LeadUnit(val label: String, val minutes: Int) {
    MINUTES("Minutes", 1), HOURS("Hours", 60), DAYS("Days", 1440)
}

/**
 * When a one-off should ring.
 *
 * The reminder hangs off the task's own start time rather than being a
 * second, unrelated timestamp. It costs the ability to be reminded at 8
 * about something scheduled for 3; what it buys is never having to set two
 * times to mean one thing.
 *
 * A repeat does not come through here at all — it rings at its start every
 * time it comes round, which `remindAtStart` says far better than any one
 * instant could.
 */
private fun reminderInstant(
    remind: Boolean,
    repeat: RepeatSpec?,
    due: Long?,
    startMinute: Int?,
    leadMinutes: Int
): Long? {
    if (!remind || repeat != null || due == null || startMinute == null) return null
    return LocalDateTime.of(LocalDate.ofEpochDay(due), timeOfDay(startMinute))
        .minusMinutes(leadMinutes.toLong())
        .atZone(ZoneId.systemDefault())
        .toInstant()
        .toEpochMilli()
}

/**
 * How early an existing task was set to ring.
 *
 * Derived from what is stored rather than stored again. A repeat keeps the
 * lead on its series, but every occurrence already carries the instant, so
 * one rule reads both back.
 */
private fun leadOf(existing: TaskWithArea?): Int {
    val task = existing?.task ?: return 0
    val remindAt = task.remindAtMs ?: return 0
    val due = task.dueEpochDay ?: return 0
    val start = task.startMinuteOfDay ?: return 0
    val startMs = LocalDateTime.of(LocalDate.ofEpochDay(due), timeOfDay(start))
        .atZone(ZoneId.systemDefault())
        .toInstant()
        .toEpochMilli()
    return ((startMs - remindAt) / 60_000L).toInt().coerceAtLeast(0)
}

/**
 * What the first chip says.
 *
 * Two segments at most. A repeat speaks for the day it lands on, so it
 * replaces the date rather than sitting next to it: "Daily 08:30", not
 * "Today, daily, 08:30, reminder".
 */
private fun whenChipLabel(
    listId: Long?,
    due: Long?,
    anytime: Boolean,
    todayEpochDay: Long,
    startMinute: Int?,
    repeat: RepeatSpec?
): String {
    val day = when {
        repeat != null -> shortRepeat(repeat)
        due == todayEpochDay -> "Today"
        due == todayEpochDay + 1 -> "Tomorrow"
        due != null -> LocalDate.ofEpochDay(due).format(ShortDate)
        anytime -> "Anytime"
        listId != null -> "List item"
        else -> "Anytime"
    }
    return listOfNotNull(day, startMinute?.let { clockLabel(it) }).joinToString(" ")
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
private fun AreaPanel(
    areas: List<AreaAssignment>,
    areaId: Long?,
    onChoose: (Long?) -> Unit
) {
    Column(modifier = Modifier.padding(top = 8.dp)) {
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
            disabledIndicatorColor = Color.Transparent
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

/**
 * How early, when none of the four offered answers is the one you wanted.
 *
 * A number and a unit rather than a plain minutes box, because "a day
 * before" is a perfectly ordinary thing to want and 1440 is not a number
 * anyone should have to produce.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomLeadDialog(
    initial: Int,
    onDismiss: () -> Unit,
    onPicked: (Int) -> Unit
) {
    val startUnit = when {
        initial > 0 && initial % 1440 == 0 -> LeadUnit.DAYS
        initial > 0 && initial % 60 == 0 -> LeadUnit.HOURS
        else -> LeadUnit.MINUTES
    }
    var unit by remember { mutableStateOf(startUnit) }
    var amount by remember {
        mutableStateOf(if (initial > 0) (initial / startUnit.minutes).toString() else "")
    }
    val value = amount.toIntOrNull()?.coerceIn(0, 999)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("How early") },
        text = {
            Column {
                TextField(
                    value = amount,
                    onValueChange = { typed -> amount = typed.filter(Char::isDigit).take(3) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    placeholder = { Text("10") },
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 12.dp)
                ) {
                    LeadUnit.entries.forEach { option ->
                        FilterChip(
                            selected = unit == option,
                            onClick = { unit = option },
                            label = { Text(option.label) }
                        )
                    }
                }
                if (value != null) {
                    Text(
                        text = leadLabel(value * unit.minutes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { value?.let { onPicked(it * unit.minutes) } },
                enabled = value != null
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
