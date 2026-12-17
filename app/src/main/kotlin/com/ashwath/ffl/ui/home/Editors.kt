package com.ashwath.ffl.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import com.ashwath.ffl.data.model.Period
import com.ashwath.ffl.data.model.Tier
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

sealed interface AreaEditorTarget {
    data class New(val tier: Tier) : AreaEditorTarget
    data class Existing(val assignment: AreaAssignment) : AreaEditorTarget
}

private val FullDate: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy")

@Composable
fun AreaEditorDialog(
    target: AreaEditorTarget,
    onDismiss: () -> Unit,
    onSave: (name: String, tier: Tier, intention: String?) -> Unit,
    onArchive: () -> Unit
) {
    val existing = target as? AreaEditorTarget.Existing
    var name by remember { mutableStateOf(existing?.assignment?.area?.name.orEmpty()) }
    var intention by remember { mutableStateOf(existing?.assignment?.intention.orEmpty()) }
    var tier by remember {
        mutableStateOf(
            when (target) {
                is AreaEditorTarget.New -> target.tier
                is AreaEditorTarget.Existing -> target.assignment.tier
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add an area" else "Edit area") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = intention,
                    onValueChange = { intention = it },
                    label = { Text("What you mean by it (optional)") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                )
                Row(
                    modifier = Modifier.padding(top = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Tier.entries.forEach { option ->
                        FilterChip(
                            selected = tier == option,
                            onClick = { tier = option },
                            label = { Text(option.label) }
                        )
                    }
                }
                if (existing != null) {
                    TextButton(
                        onClick = onArchive,
                        modifier = Modifier.padding(top = 12.dp)
                    ) {
                        Text(
                            text = "Take off the board",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(name, tier, intention.ifBlank { null }) },
                enabled = name.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PeriodEditorDialog(
    period: Period,
    onDismiss: () -> Unit,
    onSave: (Period) -> Unit,
    title: String = "This period",
    /**
     * Why the start cannot move, when it cannot.
     *
     * The period opening after a close begins the day the last one ended,
     * and periods are contiguous — that is the model, not a preference. A
     * picker that silently discarded what you chose would be worse than one
     * that is not there, so it says so instead.
     */
    lockedStartReason: String? = null
) {
    var label by remember { mutableStateOf(period.label) }
    var start by remember { mutableStateOf(period.startDate) }
    var end by remember { mutableStateOf(period.endDate) }
    var picking by remember { mutableStateOf<PickTarget?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (lockedStartReason != null) {
                    Text(
                        text = "Starts " + start.format(FullDate),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(top = 14.dp)
                    )
                    Text(
                        text = lockedStartReason,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    TextButton(
                        onClick = { picking = PickTarget.START },
                        modifier = Modifier.padding(top = 8.dp)
                    ) { Text("Starts " + start.format(FullDate)) }
                }
                TextButton(onClick = { picking = PickTarget.END }) {
                    Text("Ends " + end.format(FullDate))
                }
                if (!end.isAfter(start)) {
                    Text(
                        text = "The end needs to come after the start.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        period.copy(
                            label = label.trim().ifBlank { period.label },
                            startEpochDay = start.toEpochDay(),
                            endEpochDay = end.toEpochDay()
                        )
                    )
                },
                enabled = end.isAfter(start)
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )

    val target = picking
    if (target != null) {
        val initial = if (target == PickTarget.START) start else end
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = initial.toEpochDay() * MILLIS_PER_DAY
        )
        DatePickerDialog(
            onDismissRequest = { picking = null },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        val picked = Instant.ofEpochMilli(millis)
                            .atZone(ZoneOffset.UTC)
                            .toLocalDate()
                        if (target == PickTarget.START) start = picked else end = picked
                    }
                    picking = null
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { picking = null }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

private enum class PickTarget { START, END }

private const val MILLIS_PER_DAY = 86_400_000L

