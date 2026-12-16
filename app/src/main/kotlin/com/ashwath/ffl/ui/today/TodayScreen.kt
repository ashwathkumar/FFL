package com.ashwath.ffl.ui.today

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ashwath.ffl.data.model.TaskWithArea
import com.ashwath.ffl.ui.common.SlimTopBar
import com.ashwath.ffl.ui.theme.LocalTierColors
import com.ashwath.ffl.viewmodel.TodayUiState
import com.ashwath.ffl.viewmodel.TodayViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val DayLabel: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM")

@Composable
fun TodayScreen(
    onOpenSettings: () -> Unit,
    /** When something outside the app last asked for a blank task. */
    newTaskRequest: Long = 0L,
    viewModel: TodayViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<TaskEditorTarget?>(null) }

    // Survives rotation so the editor opens once per tap, not once per
    // composition.
    var answered by rememberSaveable { mutableStateOf(0L) }
    LaunchedEffect(newTaskRequest) {
        if (newTaskRequest != 0L && newTaskRequest != answered) {
            answered = newTaskRequest
            editing = TaskEditorTarget.New
        }
    }

    TodayContent(
        state = state,
        onAdd = { editing = TaskEditorTarget.New },
        onOpen = { editing = TaskEditorTarget.Existing(it) },
        onToggle = { task, done -> viewModel.setDone(task.task.id, done) },
        onOpenSettings = onOpenSettings
    )

    editing?.let { target ->
        TaskEditorDialog(
            target = target,
            areas = state.boardAreas,
            onDismiss = { editing = null },
            onSave = { draft ->
                when (target) {
                    TaskEditorTarget.New -> viewModel.add(draft)
                    is TaskEditorTarget.Existing ->
                        viewModel.update(target.task.task.id, draft)
                }
                editing = null
            },
            onDelete = {
                if (target is TaskEditorTarget.Existing) viewModel.delete(target.task.task.id)
                editing = null
            }
        )
    }
}

@Composable
private fun TodayContent(
    state: TodayUiState,
    onAdd: () -> Unit,
    onOpen: (TaskWithArea) -> Unit,
    onToggle: (TaskWithArea, Boolean) -> Unit,
    onOpenSettings: () -> Unit
) {
    // Today and Done today are the screen. Everything else is a drawer you
    // open on purpose, so the day is not read against a backlog.
    var upcomingOpen by rememberSaveable { mutableStateOf(false) }
    var anytimeOpen by rememberSaveable { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        SlimTopBar(
            title = "Today",
            subtitle = LocalDate.now().format(DayLabel),
            actions = {
                IconButton(onClick = onAdd) {
                    Icon(Icons.Outlined.Add, contentDescription = "Add a task")
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Outlined.Settings, contentDescription = "Settings")
                }
            }
        )

        if (state.loading) return@Column

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            // The one place the board shows up in daily life, until the morning
            // digest exists. Silent while easing off.
            if (!state.lowCapacity && state.focusAreas.isNotEmpty()) {
                item(key = "focus-strip") {
                    Text(
                        text = "Focus: " + state.focusAreas.joinToString(", "),
                        style = MaterialTheme.typography.labelMedium,
                        color = LocalTierColors.current.focus,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }
            }

            if (state.hasNothingOpen && state.doneToday.isEmpty()) {
                item(key = "empty") { EmptyToday() }
                return@LazyColumn
            }

            if (state.today.isEmpty() && state.laterToday.isEmpty()) {
                item(key = "nothing-today") { NothingToday() }
            } else {
                section("Today", state.today, onOpen, onToggle)
            }

            // Still part of the day, just not yet. Hiding it until its window
            // opened would mean a morning plan that shows nothing.
            section("Later today", state.laterToday, onOpen, onToggle)

            collapsibleSection(
                title = "Upcoming",
                tasks = state.upcoming,
                expanded = upcomingOpen,
                onHeaderClick = { upcomingOpen = !upcomingOpen },
                onOpen = onOpen,
                onToggle = onToggle,
                showDate = true
            )
            collapsibleSection(
                title = "Anytime",
                tasks = state.anytime,
                expanded = anytimeOpen,
                onHeaderClick = { anytimeOpen = !anytimeOpen },
                onOpen = onOpen,
                onToggle = onToggle
            )

            section("Done today", state.doneToday, onOpen, onToggle)
        }
    }
}

private fun LazyListScope.section(
    title: String,
    tasks: List<TaskWithArea>,
    onOpen: (TaskWithArea) -> Unit,
    onToggle: (TaskWithArea, Boolean) -> Unit,
    showDate: Boolean = false
) {
    if (tasks.isEmpty()) return
    item(key = "header-" + title) { SectionHeader(title) }
    taskItems(title, tasks, showDate, onOpen, onToggle)
    item(key = "gap-" + title) { Spacer(Modifier.height(16.dp)) }
}

private fun LazyListScope.collapsibleSection(
    title: String,
    tasks: List<TaskWithArea>,
    expanded: Boolean,
    onHeaderClick: () -> Unit,
    onOpen: (TaskWithArea) -> Unit,
    onToggle: (TaskWithArea, Boolean) -> Unit,
    showDate: Boolean = false
) {
    if (tasks.isEmpty()) return
    item(key = "header-" + title) {
        SectionHeader(
            title = title,
            count = tasks.size,
            expanded = expanded,
            onClick = onHeaderClick
        )
    }
    if (expanded) taskItems(title, tasks, showDate, onOpen, onToggle)
    item(key = "gap-" + title) { Spacer(Modifier.height(if (expanded) 16.dp else 4.dp)) }
}

private fun LazyListScope.taskItems(
    title: String,
    tasks: List<TaskWithArea>,
    showDate: Boolean,
    onOpen: (TaskWithArea) -> Unit,
    onToggle: (TaskWithArea, Boolean) -> Unit
) {
    items(tasks, key = { title + "-" + it.task.id }) { task ->
        TaskRow(
            task = task,
            showDate = showDate,
            onClick = { onOpen(task) },
            onToggle = { onToggle(task, it) }
        )
    }
}

@Composable
private fun SectionHeader(
    title: String,
    count: Int? = null,
    expanded: Boolean? = null,
    onClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title.uppercase() + if (count != null) "  " + count else "",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (expanded != null) {
            Icon(
                imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = if (expanded) "Collapse" else "Expand",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(start = 2.dp)
                    .size(18.dp)
            )
        }
    }
}

@Composable
private fun TaskRow(
    task: TaskWithArea,
    showDate: Boolean,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit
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
            if (bits.isNotEmpty() || task.task.repeats) {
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
                    Text(
                        text = bits.joinToString(" · "),
                        style = MaterialTheme.typography.labelMedium,
                        color = tint
                    )
                }
            }
        }
    }
}

@Composable
private fun NothingToday() {
    Text(
        text = "Nothing scheduled for today.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 12.dp, bottom = 12.dp)
    )
}

@Composable
private fun EmptyToday() {
    Column(modifier = Modifier.padding(top = 48.dp)) {
        Text(
            text = "Nothing written down",
            style = MaterialTheme.typography.titleMedium
        )
        Text(
            text = "Add what you want to get to. A date is optional — anything " +
                "without one waits under Anytime.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp)
        )
    }
}
