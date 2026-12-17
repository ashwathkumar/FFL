package com.ashwath.ffl.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ashwath.ffl.data.model.AreaReview
import com.ashwath.ffl.data.model.Period
import com.ashwath.ffl.data.model.PeriodReview
import com.ashwath.ffl.data.model.Tier
import com.ashwath.ffl.ui.common.SlimTopBar
import com.ashwath.ffl.ui.theme.LocalTierColors
import com.ashwath.ffl.viewmodel.ReviewUiState
import com.ashwath.ffl.viewmodel.ReviewViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val DayMonth: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM")

/**
 * Closing a period.
 *
 * Every productivity app that ends up making people feel bad does it here, on
 * the screen that asks how the last three months went. So this one does not
 * ask that. It shows what you said mattered, what there is to show for it,
 * and then spends most of its length on the question that is actually useful:
 * what matters now.
 *
 * Nothing on it is a fraction, nothing is red, and an area with nothing
 * behind it gets a question rather than a figure.
 */
@Composable
fun ReviewScreen(
    onBack: () -> Unit,
    onClosed: () -> Unit,
    viewModel: ReviewViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.done) { if (state.done) onClosed() }

    var editingNext by remember { mutableStateOf(false) }

    ReviewContent(
        state = state,
        onBack = onBack,
        onTier = viewModel::setTier,
        onNotes = viewModel::setNotes,
        onEditNext = { editingNext = true },
        onClose = viewModel::close
    )

    val next = state.next
    if (editingNext && next != null) {
        PeriodEditorDialog(
            period = next,
            title = "The next period",
            lockedStartReason = "Periods run back to back, so this one begins " +
                "where the last leaves off.",
            onDismiss = { editingNext = false },
            onSave = {
                viewModel.setNext(it)
                editingNext = false
            }
        )
    }
}

@Composable
private fun ReviewContent(
    state: ReviewUiState,
    onBack: () -> Unit,
    onTier: (Long, Tier) -> Unit,
    onNotes: (String) -> Unit,
    onEditNext: () -> Unit,
    onClose: () -> Unit
) {
    val review = state.review
    Column(modifier = Modifier.fillMaxSize()) {
        SlimTopBar(
            title = review?.period?.label ?: "Close the period",
            subtitle = review?.period?.let { dateSpan(it) },
            onBack = onBack
        )

        if (state.loading || review == null) return@Column

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "intro") { Intro(review) }

            if (review.easedOffDays > 0) {
                item(key = "eased") { EasedOff(review.easedOffDays) }
            }

            if (review.areas.isNotEmpty()) {
                item(key = "areas-label") { Label("What you said mattered") }
                items(review.areas, key = { it.area.id }) { area ->
                    AreaReviewCard(
                        area = area,
                        next = state.tiers[area.area.id] ?: area.tier,
                        onTier = { onTier(area.area.id, it) }
                    )
                }
            }

            if (review.untaggedDone > 0) {
                item(key = "untagged") { Untagged(review.untaggedDone) }
            }

            item(key = "notes-label") { Label("Anything worth remembering") }
            item(key = "notes") {
                OutlinedTextField(
                    value = state.notes,
                    onValueChange = onNotes,
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    placeholder = { Text("For you, later. Optional.") }
                )
            }

            item(key = "close") {
                CloseButton(
                    next = state.next ?: review.next,
                    busy = state.closing,
                    onEditNext = onEditNext,
                    onClose = onClose
                )
            }
        }
    }
}

@Composable
private fun Intro(review: PeriodReview) {
    Text(
        text = if (review.anythingDone) {
            "Here is what this period held. Read it, then say where each area " +
                "goes next — that is the part that matters."
        } else {
            "Nothing logged against the board this period. That happens, and " +
                "it is worth knowing before you decide what comes next."
        },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 4.dp)
    )
}

/**
 * The dip, said out loud.
 *
 * This is why ease-off is stored as spans rather than as a flag. A review
 * that skipped it would be inviting you to explain a quiet stretch to
 * yourself, and the explanation is already here: you said so at the time.
 */
@Composable
private fun EasedOff(days: Int) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = "You eased off on " + days + (if (days == 1) " day" else " days") +
                " of this period. That was a decision, and it is part of the picture.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp)
        )
    }
}

@Composable
private fun AreaReviewCard(area: AreaReview, next: Tier, onTier: (Tier) -> Unit) {
    val tierColors = LocalTierColors.current
    Surface(
        color = tierColors.container(area.tier),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(
                text = area.area.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = area.tier.label,
                style = MaterialTheme.typography.labelMedium,
                color = tierColors.accent(area.tier)
            )

            val intention = area.assignment.intention
            if (!intention.isNullOrBlank()) {
                Text(
                    text = "“" + intention + "”",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }

            if (!area.quiet) {
                Text(
                    text = tally(area),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(top = 8.dp)
                )
            } else if (area.tier == Tier.FOCUS) {
                // The one nudge this app allows itself: an offer to change
                // the goal, never a complaint about the gap.
                //
                // Focus only. A Floor is a baseline, not a goal — plenty of
                // them never produce a task in their lives and are being kept
                // perfectly well — so a quiet one is the model working, and
                // asking after it every quarter is the nagging this app is
                // built to avoid. A quiet Later needs no comment at all.
                // Only a Focus with nothing behind it is a gap between what
                // you said and what happened, and that is worth one question.
                Text(
                    text = "Nothing logged here. Still a Focus?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            Text(
                text = "Next period",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Tier.entries.forEach { tier ->
                    FilterChip(
                        selected = next == tier,
                        onClick = { onTier(tier) },
                        label = { Text(tier.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = tierColors.accent(tier).copy(alpha = 0.18f),
                            selectedLabelColor = tierColors.accent(tier)
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun Untagged(count: Int) {
    Text(
        text = "Another " + count + (if (count == 1) " thing" else " things") +
            " finished without an area on them.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 2.dp)
    )
}

/**
 * The last thing on the screen, and the only one that writes anything.
 *
 * The name and dates above it are editable because a quarter is this app's
 * default and never its unit. Six-week blocks, a sprint, a season, a stretch
 * of leave — all of it is just a start day and an end day, and the one
 * moment you actually know what shape the next one should be is this one.
 */
@Composable
private fun CloseButton(
    next: Period,
    busy: Boolean,
    onEditNext: () -> Unit,
    onClose: () -> Unit
) {
    Column(modifier = Modifier.padding(top = 12.dp)) {
        Label("What comes next")
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp)
                .clickable(onClick = onEditNext)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(text = next.label, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = dateSpan(next) + " · " + lengthOf(next),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Tap to rename it or change how long it runs.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }
        Button(
            onClick = onClose,
            enabled = !busy,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp)
        ) {
            Text("Start " + next.label)
        }
        Text(
            text = "Your areas come across with the tiers above.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp)
        )
    }
}

/** "13 weeks", "6 weeks", "10 days" — whichever reads as the unit chosen. */
private fun lengthOf(period: Period): String {
    val days = period.endEpochDay - period.startEpochDay + 1
    if (days % 7L == 0L && days >= 14L) {
        return (days / 7L).toString() + " weeks"
    }
    return days.toString() + (if (days == 1L) " day" else " days")
}

@Composable
private fun Label(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 10.dp)
    )
}

/**
 * "14 done · last on 12 Dec" — two numbers that can only go up.
 *
 * The date is the half that does the real work. A count says how busy an area
 * was; the date says whether it is still alive, which is the thing you need
 * in order to answer the question underneath it.
 */
private fun tally(area: AreaReview): String {
    val count = area.doneCount.toString() + (if (area.doneCount == 1) " thing" else " things") +
        " done"
    val last = area.lastDoneAtMs?.let {
        " · last on " + Instant.ofEpochMilli(it)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
            .format(DayMonth)
    }.orEmpty()
    return count + last
}

private fun dateSpan(period: Period): String =
    period.startDate.format(DayMonth) + " – " + period.endDate.format(DayMonth)
