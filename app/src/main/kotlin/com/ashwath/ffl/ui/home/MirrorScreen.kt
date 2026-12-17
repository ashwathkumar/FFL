package com.ashwath.ffl.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ashwath.ffl.data.model.AreaHistory
import com.ashwath.ffl.data.model.Density
import com.ashwath.ffl.data.model.ListHistory
import com.ashwath.ffl.data.model.Mirror
import com.ashwath.ffl.data.model.Tier
import com.ashwath.ffl.ui.common.SlimTopBar
import com.ashwath.ffl.ui.theme.LocalTierColors
import com.ashwath.ffl.viewmodel.MirrorUiState
import com.ashwath.ffl.viewmodel.MirrorViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val DayMonth: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM")

/**
 * How it has actually been going.
 *
 * The board says what matters; this says what has been happening. That is the
 * whole remit, and the restraint is the feature — every number here can only
 * go up, none of them has a denominator, and there is no comparison with
 * anything: not with a target, not between areas, and above all not with the
 * last period, because two totals side by side is a score with two data
 * points.
 *
 * It is pulled, never pushed. Nothing sends you here; it sits at the bottom
 * of the board and waits to be opened, because a screen like this shown to
 * you every morning is a scoreboard whatever it says.
 */
@Composable
fun MirrorScreen(
    onBack: () -> Unit,
    viewModel: MirrorViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    MirrorContent(state = state, onBack = onBack, onMove = viewModel::moveTo)
}

@Composable
private fun MirrorContent(
    state: MirrorUiState,
    onBack: () -> Unit,
    onMove: (Long, Tier) -> Unit
) {
    val mirror = state.mirror
    val today = LocalDate.now()

    Column(modifier = Modifier.fillMaxSize()) {
        SlimTopBar(
            title = "How it's been going",
            subtitle = mirror?.let { arc(it, today) },
            onBack = onBack
        )

        if (state.loading || mirror == null) return@Column

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "intro") { Intro(mirror) }

            if (mirror.easedOffDays > 0) {
                item(key = "eased") { EasedOffSoFar(mirror.easedOffDays) }
            }

            if (mirror.areas.isNotEmpty()) {
                item(key = "areas-label") { MirrorLabel("Area by area") }
                if (mirror.showStrips) {
                    item(key = "strip-key") { StripKey() }
                }
                items(mirror.areas, key = { it.area.id }) { area ->
                    AreaHistoryCard(
                        area = area,
                        today = today,
                        strips = mirror.showStrips,
                        onMove = { onMove(area.area.id, it) }
                    )
                }
            }

            if (mirror.lists.isNotEmpty()) {
                item(key = "lists-label") { MirrorLabel("Out of your lists") }
                items(mirror.lists, key = { "list-" + it.list.id }) { list ->
                    ListHistoryRow(list = list, today = today)
                }
            }

            if (mirror.untaggedDone > 0) {
                item(key = "untagged") { UntaggedSoFar(mirror.untaggedDone) }
            }

            item(key = "footer") { Footer() }
        }
    }
}

@Composable
private fun Intro(mirror: Mirror) {
    Text(
        text = when {
            !mirror.started ->
                "This period has not started yet. There will be something here " +
                    "once it has."
            !mirror.anythingDone ->
                "Nothing logged against the board yet this period. Not a verdict " +
                    "on anything — just what there is so far."
            else ->
                "What has been happening, area by area. Counts and dates only: " +
                    "nothing here is out of anything."
        },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 4.dp)
    )
}

/**
 * The dip, said out loud, before anything that might be read against it.
 *
 * Same sentence the review earns its keep with. A quiet fortnight you chose
 * is not a quiet fortnight that happened to you, and the app knows which this
 * was because you told it at the time.
 */
@Composable
private fun EasedOffSoFar(days: Int) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = "You eased off on " + days + (if (days == 1) " day" else " days") +
                " of this period so far. That was a decision, and it is part of " +
                "the picture.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp)
        )
    }
}

@Composable
private fun StripKey() {
    Text(
        text = "Each strip runs from the start of the period to this week, " +
            "one mark a week.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun AreaHistoryCard(
    area: AreaHistory,
    today: LocalDate,
    strips: Boolean,
    onMove: (Tier) -> Unit
) {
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
                if (strips) {
                    WeekStrip(
                        weeks = area.weeks,
                        accent = tierColors.accent(area.tier),
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }
                Text(
                    text = tallyOf(area.doneCount, area.lastDoneAtMs, today),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(top = 8.dp)
                )
            } else if (area.tier == Tier.FOCUS) {
                // The one nudge this app allows itself, and the only control
                // on the screen: an offer to change the goal, never a
                // complaint about the gap.
                //
                // Focus only, for the same reason as in the review. A Floor
                // is a baseline and plenty of them never produce a task in
                // their lives; a quiet Later is a decision already taken.
                // Only a Focus with nothing behind it is a gap between what
                // you said and what happened, and the useful question there
                // is whether the goal still stands.
                Text(
                    text = "Nothing logged here. Still a Focus?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(top = 10.dp)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { onMove(Tier.FLOOR) }) { Text("Move to Floor") }
                    TextButton(onClick = { onMove(Tier.LATER) }) { Text("Move to Later") }
                }
            }
        }
    }
}

/**
 * One mark a week, presence only.
 *
 * A week with nothing in it draws nothing at all — no track, no outline, no
 * gridline — so the strip can only ever show what happened. Its slot is still
 * there, because a mark has to sit where it belongs in time, but there is
 * nothing in it to read as a gap.
 *
 * Density comes in three fixed steps rather than from the busiest week. A
 * relative scale would be answering "compared to your best?", and this screen
 * does not take that question.
 */
@Composable
private fun WeekStrip(
    weeks: List<Density>,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(16.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        weeks.forEach { density ->
            if (density == Density.NONE) {
                Spacer(modifier = Modifier.weight(1f))
            } else {
                Spacer(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(3.dp))
                        .background(accent.copy(alpha = alphaOf(density)))
                )
            }
        }
    }
}

private fun alphaOf(density: Density): Float = when (density) {
    Density.NONE -> 0f
    Density.SOME -> 0.32f
    Density.MORE -> 0.62f
    Density.MOST -> 1f
}

@Composable
private fun ListHistoryRow(list: ListHistory, today: LocalDate) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            list.list.colorArgb?.let { argb ->
                Box(
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(Color(argb))
                )
            }
            Text(
                text = list.list.name,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Text(
            text = tallyOf(list.doneCount, list.lastDoneAtMs, today),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun UntaggedSoFar(count: Int) {
    Text(
        text = "Another " + count + (if (count == 1) " thing" else " things") +
            " finished without an area on them.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 2.dp)
    )
}

@Composable
private fun Footer() {
    Text(
        text = "No targets, no percentages, and nothing from the last period to " +
            "measure this one against. Only what you have done and when you last " +
            "did it.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 16.dp)
    )
}

@Composable
private fun MirrorLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 10.dp)
    )
}

/**
 * "14 things · most recently yesterday".
 *
 * The date is the half that does the work. A count says how busy something
 * was; the date says whether it is still alive. "Last touched 3 days ago" is
 * a mirror, and "2 of 5 this week" is a scold, out of the same data.
 */
private fun tallyOf(count: Int, lastMs: Long?, today: LocalDate): String {
    val things = count.toString() + (if (count == 1) " thing" else " things")
    val last = lastMs?.let { " · most recently " + recency(it, today) }.orEmpty()
    return things + last
}

private fun recency(ms: Long, today: LocalDate): String {
    val date = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate()
    val days = today.toEpochDay() - date.toEpochDay()
    return when {
        days <= 0L -> "today"
        days == 1L -> "yesterday"
        days < 7L -> days.toString() + " days ago"
        else -> "on " + date.format(DayMonth)
    }
}

/**
 * Where you are in the period, never how far through it.
 *
 * "Week 6" is a position. "6 of 15" is a progress bar with a sentence on.
 */
private fun arc(mirror: Mirror, today: LocalDate): String {
    val period = mirror.period
    if (!mirror.started) {
        return period.label + " · starts " + period.startDate.format(DayMonth)
    }
    val ending = if (period.endDate.isBefore(today)) {
        " · ended " + period.endDate.format(DayMonth)
    } else {
        " · ends " + period.endDate.format(DayMonth)
    }
    return period.label + " · week " + mirror.weeksElapsed + ending
}
