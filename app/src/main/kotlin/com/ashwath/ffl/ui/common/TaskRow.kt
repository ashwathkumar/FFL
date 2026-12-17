package com.ashwath.ffl.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.ashwath.ffl.data.model.TaskWithArea
import com.ashwath.ffl.ui.theme.listChipOf
import com.ashwath.ffl.ui.theme.LocalTierColors
import com.ashwath.ffl.ui.today.windowLabel
import java.time.LocalDate
import java.time.format.DateTimeFormatter

internal val DayLabel: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM")

/**
 * One task, wherever it is being shown.
 *
 * Shared between the day and a list on purpose. A task that turns up in both
 * has to look like the same task in both, or the two screens start reading
 * as two different sets of work.
 */
@Composable
fun TaskRow(
    task: TaskWithArea,
    showDate: Boolean,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
    /** Off inside a list, where saying which list it is in says nothing. */
    showList: Boolean = true
) {
    val tierColors = LocalTierColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = task.task.isDone, onCheckedChange = onToggle)
        Column(modifier = Modifier.padding(start = 4.dp)) {
            Text(
                text = task.task.title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (task.task.isDone) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                textDecoration = if (task.task.isDone) TextDecoration.LineThrough else null
            )
            val bits = buildList {
                if (showDate) {
                    task.task.dueEpochDay?.let {
                        add(LocalDate.ofEpochDay(it).format(DayLabel))
                    }
                }
                windowLabel(task.task.startMinuteOfDay, task.task.endMinuteOfDay)
                    ?.let { add(it) }
                task.areaName?.let { add(it) }
            }
            // Something that arrived in the day out of a body of work should
            // say which, or it reads as having come from nowhere. It gets a
            // chip rather than another word in the line because a list is a
            // place, and because a place can be given a colour.
            val list = if (showList) task.listName else null
            if (bits.isNotEmpty() || task.task.repeats || list != null) {
                // A task wears the colour of the tier its area sits in, so a
                // glance at the day says where the day is going.
                val tint = task.tier?.let { tierColors.accent(it) }
                    ?: MaterialTheme.colorScheme.onSurfaceVariant
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (task.task.repeats) {
                        Icon(
                            imageVector = Icons.Outlined.Repeat,
                            contentDescription = "Repeats",
                            tint = tint,
                            modifier = Modifier
                                .size(13.dp)
                                .padding(end = 1.dp)
                        )
                        Spacer(Modifier.size(4.dp))
                    }
                    if (bits.isNotEmpty()) {
                        Text(
                            text = bits.joinToString(" · "),
                            style = MaterialTheme.typography.labelMedium,
                            color = tint
                        )
                    }
                    if (list != null) {
                        if (bits.isNotEmpty()) Spacer(Modifier.size(6.dp))
                        ListChipLabel(name = list, colorArgb = task.listColorArgb)
                    }
                }
            }
        }
    }
}

/**
 * A list's name, wearing the list's colour.
 *
 * Small and quiet on purpose: it says where this came from, and the row's
 * own tier accent still says what kind of attention it is owed. Two colour
 * systems on one line only works while one of them whispers.
 */
@Composable
fun ListChipLabel(name: String, colorArgb: Int?) {
    val chip = listChipOf(colorArgb)
    Text(
        text = name,
        style = MaterialTheme.typography.labelMedium,
        color = chip.content,
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(chip.container)
            .padding(horizontal = 6.dp, vertical = 1.dp)
    )
}
