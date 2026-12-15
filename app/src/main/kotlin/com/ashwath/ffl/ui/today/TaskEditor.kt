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
import com.ashwath.ffl.data.model.TaskWithArea
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

sealed interface TaskEditorTarget {
    data object New : TaskEditorTarget
    data class Existing(val task: TaskWithArea) : TaskEditorTarget
}

private val ShortDate: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM")
private val ReminderStamp: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM, h:mm a")
private const val MILLIS_PER_DAY = 86_400_000L

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TaskEditorDialog(
    target: TaskEditorTarget,
    areas: List<AreaAssignment>,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        notes: String?,
        areaId: Long?,
        dueEpochDay: Long?,
        remindAtMs: Long?
    ) -> Unit,
    onDelete: () -> Unit
) {
    val existing = (target as? TaskEditorTarget.Existing)?.task
    val todayEpochDay = LocalDate.now().toEpochDay()

    var title by remember { mutableStateOf(existing?.task?.title.orEmpty()) }
    var notes by remember { mutableStateOf(existing?.task?.notes.orEmpty()) }
    var areaId by remember { mutableStateOf(existing?.task?.areaId) }
    var due by remember {
        mutableStateOf(if (existing == null) todayEpochDay else existing.task.dueEpochDay)
    }
    var remindAt by remember { mutableStateOf(existing?.task?.remindAtMs) }

    var pickingDue by remember { mutableStateOf(false) }
    var pickingReminderDay by remember { mutableStateOf(false) }
    var reminderDay by remember { mutableStateOf<LocalDate?>(null) }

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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                        selected = due == null,
                        onClick = { due = null },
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

                Label("Remind me")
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
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(title, notes.ifBlank { null }, areaId, due, remindAt) },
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

    // A reminder is a day then a time, picked in that order.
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
        val timeState = rememberTimePickerState(
            initialHour = existingTime?.hour ?: 9,
            initialMinute = existingTime?.minute ?: 0,
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { reminderDay = null },
            title = { Text("Reminder time") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(onClick = {
                    remindAt = LocalDateTime.of(pendingDay, java.time.LocalTime.of(
                        timeState.hour, timeState.minute
                    )).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    reminderDay = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { reminderDay = null }) { Text("Cancel") }
            }
        )
    }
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
