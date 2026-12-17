package com.ashwath.ffl.ui.lists

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ashwath.ffl.data.model.TaskListSummary
import com.ashwath.ffl.ui.common.SlimTopBar
import com.ashwath.ffl.ui.theme.listChipOf
import com.ashwath.ffl.viewmodel.ListsViewModel

/**
 * Every list you keep.
 *
 * A list earns its place by being somewhere things can sit without arriving
 * anywhere else, so this screen is the only route into most of them. It says
 * how much is still open where there is some, and nothing where there is
 * none — an empty list is a list that worked, not one to be prodded about.
 */
@Composable
fun ListsScreen(
    onOpenList: (Long) -> Unit,
    viewModel: ListsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var naming by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        SlimTopBar(
            title = "Lists",
            actions = {
                IconButton(onClick = { naming = true }) {
                    Icon(Icons.Outlined.Add, contentDescription = "Add a list")
                }
            }
        )

        if (state.loading) return@Column

        if (state.lists.isEmpty()) {
            NoLists(onAdd = { naming = true })
            return@Column
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "blurb") {
                Text(
                    text = "Things you mean to get to, kept out of the way until " +
                        "you give one a day.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }
            items(state.lists, key = { it.list.id }) { summary ->
                ListCard(summary = summary, onClick = { onOpenList(summary.list.id) })
            }
        }
    }

    if (naming) {
        ListNameDialog(
            title = "New list",
            initial = "",
            initialColorArgb = null,
            onDismiss = { naming = false },
            onSave = { name, color ->
                viewModel.addList(name, color)
                naming = false
            }
        )
    }
}

/**
 * One list, wearing its colour.
 *
 * The card is tinted rather than given a dot beside the name, which is how
 * the board already says what tier an area is in. A colour you chose should
 * be the thing you see from across the screen; a 10dp dot is a footnote.
 *
 * The same `listChipOf` the task rows use, so a list is the same colour
 * wherever it turns up, and no colour still means the plain surface.
 */
@Composable
private fun ListCard(summary: TaskListSummary, onClick: () -> Unit) {
    val chip = listChipOf(summary.list.colorArgb)
    Surface(
        color = chip.container,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = summary.list.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            // Nothing where there is nothing. A list showing "0" would be
            // absence rendered as a number, which is the one thing this app
            // does not do.
            if (summary.openCount > 0) {
                Text(
                    text = summary.openCount.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun NoLists(onAdd: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 48.dp, start = 28.dp, end = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "No lists yet",
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center
        )
        Text(
            text = "A list holds a body of work — a project, a pile of books, " +
                "things for someday. What is in one stays out of Today and out " +
                "of Anytime until you give it a day.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp)
        )
        Button(onClick = onAdd, modifier = Modifier.padding(top = 20.dp)) {
            Text("Add a list")
        }
    }
}
