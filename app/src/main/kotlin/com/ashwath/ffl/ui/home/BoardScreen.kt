package com.ashwath.ffl.ui.home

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ashwath.ffl.data.model.AreaAssignment
import com.ashwath.ffl.data.model.Period
import com.ashwath.ffl.data.model.Tier
import com.ashwath.ffl.ui.common.SlimTopBar
import com.ashwath.ffl.ui.theme.LocalTierColors
import com.ashwath.ffl.viewmodel.BoardUiState
import com.ashwath.ffl.viewmodel.BoardViewModel
import java.time.format.DateTimeFormatter

private val DayMonth: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM")

@Composable
fun BoardScreen(
    onClosePeriod: () -> Unit,
    onOpenMirror: () -> Unit,
    viewModel: BoardViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var editorTarget by remember { mutableStateOf<AreaEditorTarget?>(null) }
    var editingPeriod by remember { mutableStateOf(false) }

    BoardContent(
        state = state,
        onAddArea = { editorTarget = AreaEditorTarget.New(it) },
        onOpenArea = { editorTarget = AreaEditorTarget.Existing(it) },
        onEditPeriod = { editingPeriod = true },
        onClosePeriod = onClosePeriod,
        onOpenMirror = onOpenMirror,
        onEaseOff = viewModel::startLowCapacity,
        onResume = viewModel::endLowCapacity
    )

    editorTarget?.let { target ->
        AreaEditorDialog(
            target = target,
            onDismiss = { editorTarget = null },
            onSave = { name, tier, intention ->
                when (target) {
                    is AreaEditorTarget.New -> viewModel.addArea(name, tier, intention)
                    is AreaEditorTarget.Existing ->
                        viewModel.updateArea(target.assignment.area.id, name, tier, intention)
                }
                editorTarget = null
            },
            onArchive = {
                if (target is AreaEditorTarget.Existing) {
                    viewModel.archiveArea(target.assignment.area.id)
                }
                editorTarget = null
            }
        )
    }

    val period = state.period
    if (editingPeriod && period != null) {
        PeriodEditorDialog(
            period = period,
            onDismiss = { editingPeriod = false },
            onSave = {
                viewModel.updatePeriod(it)
                editingPeriod = false
            }
        )
    }
}

@Composable
private fun BoardContent(
    state: BoardUiState,
    onAddArea: (Tier) -> Unit,
    onOpenArea: (AreaAssignment) -> Unit,
    onEditPeriod: () -> Unit,
    onClosePeriod: () -> Unit,
    onOpenMirror: () -> Unit,
    onEaseOff: () -> Unit,
    onResume: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        SlimTopBar(
            title = state.period?.label ?: "FFL",
            subtitle = state.period?.let { dateRange(it) },
            actions = {
                if (!state.isLowCapacity) {
                    TextButton(onClick = onEaseOff) { Text("Ease off") }
                }
                IconButton(onClick = { onAddArea(Tier.FOCUS) }) {
                    Icon(Icons.Outlined.Add, contentDescription = "Add an area")
                }
            }
        )

        if (state.loading) return@Column

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (state.isLowCapacity) {
                item(key = "easing") { EasingOffBanner(onResume = onResume) }
            }

            // Said once, at the top, with no colour and no exclamation mark.
            // A period that quietly rolls past its end stops meaning anything,
            // and the question it raises is worth asking — but it is an offer,
            // and it waits as long as it has to.
            val period = state.period
            if (period != null && period.hasEnded() && !state.isLowCapacity) {
                item(key = "ended") {
                    PeriodEnded(period = period, onClose = onClosePeriod)
                }
            }

            if (state.isEmpty) {
                item(key = "empty") { EmptyBoard(onAdd = { onAddArea(Tier.FOCUS) }) }
                return@LazyColumn
            }

            // While easing off, Focus and Later are out of sight on purpose.
            val tiers = if (state.isLowCapacity) {
                listOf(Tier.FLOOR to state.floor)
            } else {
                listOf(
                    Tier.FOCUS to state.focus,
                    Tier.FLOOR to state.floor,
                    Tier.LATER to state.later
                )
            }

            tiers.forEach { (tier, areas) ->
                item(key = "header-" + tier.name) { TierHeader(tier) }
                if (areas.isEmpty()) {
                    item(key = "hint-" + tier.name) { TierEmptyHint(tier) }
                } else {
                    items(areas, key = { it.area.id }) { assignment ->
                        AreaCard(assignment = assignment, onClick = { onOpenArea(assignment) })
                    }
                }
                item(key = "gap-" + tier.name) { Spacer(Modifier.height(12.dp)) }
            }

            if (!state.isLowCapacity) {
                item(key = "mirror") { MirrorRow(onClick = onOpenMirror) }
                item(key = "period-actions") {
                    Row {
                        TextButton(onClick = onEditPeriod) { Text("Edit this period") }
                        TextButton(onClick = onClosePeriod) { Text("Close it") }
                    }
                }
            }
        }
    }
}

@Composable
private fun TierHeader(tier: Tier) {
    val tierColors = LocalTierColors.current
    Column(modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)) {
        Text(
            text = tier.label.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = tierColors.accent(tier)
        )
        Text(
            text = tier.blurb,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun TierEmptyHint(tier: Tier) {
    Text(
        text = if (tier == Tier.LATER) "Nothing parked." else "Nothing here yet.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 8.dp)
    )
}

@Composable
private fun AreaCard(assignment: AreaAssignment, onClick: () -> Unit) {
    val tierColors = LocalTierColors.current
    Surface(
        color = tierColors.container(assignment.tier),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(
                text = assignment.area.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            val intention = assignment.intention
            if (!intention.isNullOrBlank()) {
                Text(
                    text = intention,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
    }
}

/**
 * The way in to the mirror, kept at the bottom of the board on purpose.
 *
 * Not a tab. A screen about what has been happening, sitting where you land
 * every time you open the app, is a scoreboard however carefully it is
 * worded — so it lives one tap further in, below the things you came here to
 * do, and nothing ever sends you to it.
 *
 * Gone entirely while easing off. The board has just narrowed to your Floor
 * on purpose; a look back at the last six weeks is exactly the wrong offer to
 * make at that moment.
 */
@Composable
private fun MirrorRow(onClick: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(
                text = "How it's been going",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = "What has actually been happening, area by area. " +
                    "No targets, no scores.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

@Composable
private fun PeriodEnded(period: Period, onClose: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = period.label + " ended on " + period.endDate.format(DayMonth),
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = "Nothing is overdue and nothing is waiting on you. When you " +
                    "want to, look back at it and sort what comes next.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
            TextButton(onClick = onClose, modifier = Modifier.padding(top = 4.dp)) {
                Text("Close " + period.label)
            }
        }
    }
}

@Composable
private fun EasingOffBanner(onResume: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = "Easing off", style = MaterialTheme.typography.titleMedium)
            Text(
                text = "Showing your Floor only. Focus and Later are still there, " +
                    "waiting, not slipping.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
            TextButton(onClick = onResume, modifier = Modifier.padding(top = 4.dp)) {
                Text("Back to the full board")
            }
        }
    }
}

@Composable
private fun EmptyBoard(onAdd: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 48.dp, start = 8.dp, end = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Nothing on the board yet",
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center
        )
        Text(
            text = "Add the parts of life you want to keep an eye on this period. " +
                "You can move them between Focus, Floor and Later whenever things change.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp)
        )
        Button(onClick = onAdd, modifier = Modifier.padding(top = 20.dp)) {
            Text("Add an area")
        }
    }
}

private fun dateRange(period: Period): String =
    period.startDate.format(DayMonth) + " – " + period.endDate.format(DayMonth)
