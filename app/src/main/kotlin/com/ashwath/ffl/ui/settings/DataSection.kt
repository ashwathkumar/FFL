package com.ashwath.ffl.ui.settings

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ashwath.ffl.viewmodel.BackupViewModel
import com.ashwath.ffl.viewmodel.PendingRestore
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val CopyStamp: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM, h:mm a")

/**
 * Saving a copy, sending one, and putting one back.
 *
 * Three actions rather than a single "Backup" button, because they go to
 * three different places and a person already knows which one they want. The
 * file picker writes somewhere on the phone; the share sheet is how a copy
 * reaches Drive or an email, since Drive does not offer its folders to the
 * picker; and Android's own backup needs nothing at all, which is the whole
 * reason it is worth a line of text.
 */
@Composable
fun DataSection(viewModel: BackupViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val save = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> uri?.let(viewModel::saveTo) }

    // Anything, on purpose. A backup that has come back from a cloud app can
    // arrive typed as plain bytes, and a picker that greys out the file you
    // came for is worse than one that shows a few you do not want.
    val open = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(viewModel::examine) }

    LaunchedEffect(state.shareUri) {
        val uri = state.shareUri ?: return@LaunchedEffect
        val send = Intent(Intent.ACTION_SEND)
            .setType("application/json")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_SUBJECT, "FFL backup")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(send, "Send a copy"))
        viewModel.shareHandled()
    }

    Column(modifier = Modifier.padding(top = 20.dp)) {
        SectionLabel("Your data")
        Text(
            text = "Everything lives on this phone. A copy is one file you can " +
                "read, keep anywhere, and load back.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        ActionRow(
            title = "Save a copy",
            blurb = "Choose where to put the file.",
            enabled = !state.busy,
            onClick = { save.launch(viewModel.suggestedFileName()) }
        )
        ActionRow(
            title = "Send a copy",
            blurb = "Hand it to Drive, email, or anything else that takes a file.",
            enabled = !state.busy,
            onClick = viewModel::share
        )
        ActionRow(
            title = "Load a copy",
            blurb = "Replaces what is here with what is in the file.",
            enabled = !state.busy,
            onClick = { open.launch(arrayOf("*/*")) }
        )

        state.snapshotAtMs?.let { at ->
            val stamp = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).format(CopyStamp)
            Text(
                text = "Android's own backup has a copy as of " + stamp + ".",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        state.note?.let { note ->
            Text(
                text = note,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 10.dp)
            )
        }
        state.problem?.let { problem ->
            Text(
                text = problem,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 10.dp)
            )
        }
    }

    state.pending?.let { pending ->
        ReplaceEverythingDialog(
            pending = pending,
            onDismiss = viewModel::cancelRestore,
            onConfirm = viewModel::confirmRestore
        )
    }
}

@Composable
private fun ActionRow(
    title: String,
    blurb: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 12.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = if (enabled) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
        )
        Text(
            text = blurb,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * The one place in the app that is allowed to be blunt.
 *
 * Loading a copy is the only thing here that destroys something, so it is the
 * only thing that gets a red button and a sentence saying so. It also says
 * what is in the file, because "are you sure?" over an unnamed file is a
 * question nobody can actually answer.
 */
@Composable
private fun ReplaceEverythingDialog(
    pending: PendingRestore,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val written = pending.backup.exportedAtMs
        .takeIf { it > 0 }
        ?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).format(CopyStamp) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Replace everything?") },
        text = {
            Column {
                Text(
                    text = "That file holds " + countLine(pending) + "." +
                        (written?.let { " It was written on " + it + "." } ?: "")
                )
                Text(
                    text = "Loading it removes what is on this phone now — every " +
                        "area, task and repeat — and puts the file's contents in " +
                        "their place. There is no undo.",
                    modifier = Modifier.padding(top = 12.dp)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Replace", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

private fun countLine(pending: PendingRestore): String {
    val parts = buildList {
        add(plural(pending.areas, "area", "areas"))
        add(plural(pending.tasks, "task", "tasks"))
        if (pending.repeats > 0) add(plural(pending.repeats, "repeat", "repeats"))
        if (pending.lists > 0) add(plural(pending.lists, "list", "lists"))
    }
    return when (parts.size) {
        1 -> parts[0]
        2 -> parts[0] + " and " + parts[1]
        else -> parts.dropLast(1).joinToString(", ") + " and " + parts.last()
    }
}

private fun plural(count: Int, one: String, many: String): String =
    count.toString() + " " + (if (count == 1) one else many)
