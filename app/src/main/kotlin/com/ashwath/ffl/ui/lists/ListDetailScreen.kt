package com.ashwath.ffl.ui.lists

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ashwath.ffl.data.repository.ListDeletion
import com.ashwath.ffl.ui.common.SlimTopBar
import com.ashwath.ffl.ui.common.TaskRow
import com.ashwath.ffl.ui.today.TaskEditorDialog
import com.ashwath.ffl.ui.today.TaskEditorTarget
import com.ashwath.ffl.ui.theme.listChipOf
import com.ashwath.ffl.viewmodel.BoardViewModel
import com.ashwath.ffl.viewmodel.ListDetailViewModel

/**
 * One list, whole.
 *
 * This is the only screen that shows everything in a list, which is exactly
 * what lets the rest of the app leave its contents alone. A task here turns
 * up in the day only if it has been given a day.
 */
@Composable
fun ListDetailScreen(
    onBack: () -> Unit,
    viewModel: ListDetailViewModel = hiltViewModel(),
    boardViewModel: BoardViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val board by boardViewModel.uiState.collectAsStateWithLifecycle()
    val deletion by viewModel.deletion.collectAsStateWithLifecycle()

    var editing by remember { mutableStateOf<TaskEditorTarget?>(null) }
    var renaming by remember { mutableStateOf(false) }
    var showingDone by remember { mutableStateOf(false) }

    // The list wears its colour here too, as a band behind the header.
    // Opening a yellow card onto a screen with no yellow on it made the
    // colour look like a label on the index rather than the list's own.
    val chip = listChipOf(state.list?.colorArgb)

    Column(modifier = Modifier.fillMaxSize()) {
        SlimTopBar(
            title = state.list?.name ?: "List",
            modifier = Modifier.background(chip.container),
            onBack = onBack,
            actions = {
                TextButton(onClick = { renaming = true }) { Text("Edit") }
                IconButton(onClick = { editing = TaskEditorTarget.New }) {
                    Icon(Icons.Outlined.Add, contentDescription = "Add to this list")
                }
            }
        )

        if (state.loading) return@Column

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 48.dp)
        ) {
            if (state.isEmpty) {
                item(key = "empty") {
                    Text(
                        text = "Nothing in here yet. What goes in a list stays out " +
                            "of Today and out of Anytime until you give it a day.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 16.dp)
                    )
                }
            }

            items(state.open, key = { it.task.id }) { task ->
                TaskRow(
                    task = task,
                    showDate = true,
                    showList = false,
                    onClick = { editing = TaskEditorTarget.Existing(task) },
                    onToggle = { viewModel.setDone(task.task.id, it) }
                )
            }

            if (state.done.isNotEmpty()) {
                item(key = "done-header") {
                    TextButton(
                        onClick = { showingDone = !showingDone },
                        modifier = Modifier.padding(top = 12.dp)
                    ) {
                        Text(
                            if (showingDone) "Hide what is done"
                            else "Done  " + state.done.size
                        )
                    }
                }
                if (showingDone) {
                    items(state.done, key = { it.task.id }) { task ->
                        TaskRow(
                            task = task,
                            showDate = true,
                            showList = false,
                            onClick = { editing = TaskEditorTarget.Existing(task) },
                            onToggle = { viewModel.setDone(task.task.id, it) }
                        )
                    }
                }
            }

            item(key = "delete") {
                TextButton(
                    onClick = viewModel::askToDelete,
                    modifier = Modifier.padding(top = 20.dp)
                ) {
                    Text("Delete this list", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    editing?.let { target ->
        TaskEditorDialog(
            target = target,
            areas = board.focus + board.floor + board.later,
            openedInList = state.list?.id,
            onDismiss = { editing = null },
            onSave = { draft ->
                when (target) {
                    is TaskEditorTarget.New -> viewModel.addTask(draft)
                    is TaskEditorTarget.Existing ->
                        viewModel.updateTask(target.task.task.id, draft)
                }
                editing = null
            },
            onDelete = {
                if (target is TaskEditorTarget.Existing) {
                    viewModel.deleteTask(target.task.task.id)
                }
                editing = null
            }
        )
    }

    if (renaming) {
        ListNameDialog(
            title = "Edit list",
            initial = state.list?.name.orEmpty(),
            initialColorArgb = state.list?.colorArgb,
            onDismiss = { renaming = false },
            onSave = { name, color ->
                viewModel.edit(name, color)
                renaming = false
            }
        )
    }

    deletion?.let { pending ->
        DeleteListDialog(
            deletion = pending,
            onDismiss = viewModel::cancelDelete,
            onConfirm = { viewModel.confirmDelete(onBack) }
        )
    }
}

/**
 * Says what is about to be lost, in numbers, before it is lost.
 *
 * Deleting a list takes its undated contents with it — the alternative was
 * emptying forty items into Anytime, which is the clutter the list existed
 * to prevent. Anything with a date, or put in Anytime on purpose, is already
 * visible elsewhere and is cut loose instead, which this says too: a
 * confirmation that overstates the damage gets ignored as fast as one that
 * understates it.
 */
@Composable
private fun DeleteListDialog(
    deletion: ListDeletion,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete “" + deletion.list.name + "”?") },
        text = {
            Column {
                Text(
                    text = when {
                        deletion.isEmpty -> "It is empty, so nothing goes with it."
                        deletion.goingAway == 0 -> plural(deletion.surviving) +
                            " in here already " + sit(deletion.surviving) +
                            " somewhere else — a day of " + its(deletion.surviving) +
                            " own, or Anytime — so only the list goes."
                        else -> plural(deletion.goingAway) + " in here " +
                            (if (deletion.goingAway == 1) "lives" else "live") +
                            " nowhere else, and will be deleted with the list."
                    }
                )
                if (deletion.goingAway > 0 && deletion.surviving > 0) {
                    Text(
                        text = "The other " + deletion.surviving + " already " +
                            sit(deletion.surviving) + " somewhere else — a day of " +
                            its(deletion.surviving) + " own, or Anytime — so " +
                            (if (deletion.surviving == 1) "it carries" else "they carry") +
                            " on without the list.",
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
                if (deletion.goingAway > 0) {
                    Text(
                        text = "There is no undo.",
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Delete", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

private fun plural(count: Int): String =
    count.toString() + (if (count == 1) " task" else " tasks")

private fun sit(count: Int): String = if (count == 1) "sits" else "sit"

private fun its(count: Int): String = if (count == 1) "its" else "their"
