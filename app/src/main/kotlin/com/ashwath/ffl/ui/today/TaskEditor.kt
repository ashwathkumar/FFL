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
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ashwath.ffl.data.model.AreaAssignment
import com.ashwath.ffl.data.model.TaskWithArea
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

sealed interface TaskEditorTarget {
    data object New : TaskEditorTarget
    data class Existing(val task: TaskWithArea) : TaskEditorTarget
}

private val ShortDate: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM")
private const val MILLIS_PER_DAY = 86_400_000L

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TaskEditorDialog(
    target: TaskEditorTarget,
    areas: List<AreaAssignment>,
    onDismiss: () -> Unit,
    onSave: (title: String, notes: String?, areaId: Long?, dueEpochDay: Long?) -> Unit,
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
    var picking by remember { mutableStateOf(false) }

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
                TextButton(onClick = { picking = true }) {
                    val other = due?.takeIf { it != todayEpochDay && it != todayEpochDay + 1 }
                    Text(
                        if (other != null) LocalDate.ofEpochDay(other).format(ShortDate)
                        else "Pick a day"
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
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(title, notes.ifBlank { null }, areaId, due) },
                enabled = title.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )

    if (picking) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = (due ?: todayEpochDay) * MILLIS_PER_DAY
        )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        due = Instant.ofEpochMilli(millis)
                            .atZone(ZoneOffset.UTC)
                            .toLocalDate()
                            .toEpochDay()
                    }
                    picking = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text("Cancel") } }
        ) {
            DatePicker(state = pickerState)
        }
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
