package com.ashwath.ffl.ui.lists

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.ashwath.ffl.ui.theme.hsv
import com.ashwath.ffl.ui.theme.listChipOf
import kotlin.math.roundToInt

/**
 * Naming a list, and giving it a colour if you want one.
 *
 * Any colour, deliberately — a curated set would have been safer for the
 * app's own vocabulary, but it is your list and the rendering is pinned to a
 * readable band either way, so nothing you can pick here breaks a screen.
 *
 * No colour stays a real answer rather than a shade of grey you have to
 * hunt for, so it is a button and not a slider position.
 */
@Composable
fun ListNameDialog(
    title: String,
    initial: String,
    initialColorArgb: Int?,
    onDismiss: () -> Unit,
    onSave: (String, Int?) -> Unit
) {
    var name by remember { mutableStateOf(initial) }
    var coloured by remember { mutableStateOf(initialColorArgb != null) }

    val seed = remember(initialColorArgb) {
        FloatArray(3).also {
            AndroidColor.colorToHSV(initialColorArgb ?: DEFAULT_COLOR, it)
        }
    }
    var hue by remember { mutableFloatStateOf(seed[0]) }
    var saturation by remember { mutableFloatStateOf(seed[1]) }
    var value by remember { mutableFloatStateOf(seed[2]) }

    val picked = hsv(hue, saturation, value)
    val argb = if (coloured) picked.toArgb() else null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    placeholder = { Text("Kitchen, Books to read, Someday") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // The preview is the chip as it will actually appear, not the
                // raw colour: what you pick is a hue, what you see is how the
                // app will wear it.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val chip = listChipOf(argb)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(chip.container)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = name.ifBlank { "Preview" },
                            style = MaterialTheme.typography.labelMedium,
                            color = chip.content
                        )
                    }
                    TextButton(
                        onClick = { coloured = !coloured },
                        modifier = Modifier.padding(start = 4.dp)
                    ) {
                        Text(if (coloured) "No colour" else "Add a colour")
                    }
                }

                if (coloured) {
                    Swatches(
                        selected = argb,
                        onPick = { pick ->
                            val parts = FloatArray(3)
                            AndroidColor.colorToHSV(pick, parts)
                            hue = parts[0]
                            saturation = parts[1]
                            value = parts[2]
                        }
                    )
                    Rail(
                        brush = Brush.horizontalGradient(
                            (0..6).map { hsv(it * 60f, 1f, 1f) }
                        ),
                        position = hue / 360f,
                        onPosition = { hue = it * 360f }
                    )
                    Rail(
                        brush = Brush.horizontalGradient(
                            listOf(hsv(hue, 0f, value), hsv(hue, 1f, value))
                        ),
                        position = saturation,
                        onPosition = { saturation = it }
                    )
                    Rail(
                        brush = Brush.horizontalGradient(
                            listOf(hsv(hue, saturation, 0f), hsv(hue, saturation, 1f))
                        ),
                        position = value,
                        onPosition = { value = it }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(name, argb) },
                enabled = name.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

/** A dusty blue, so turning colour on lands somewhere usable. */
private const val DEFAULT_COLOR = 0xFF4C7DA8.toInt()

private val THUMB = 20.dp

/**
 * One gradient rail you drag along.
 *
 * Hand-rolled rather than a themed slider: the whole point of these three is
 * that the track carries the information, and a component that owns its own
 * track colour has nowhere to put it.
 */
@Composable
private fun Rail(brush: Brush, position: Float, onPosition: (Float) -> Unit) {
    var width by remember { mutableIntStateOf(1) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(32.dp)
            .onSizeChanged { width = it.width.coerceAtLeast(1) }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    onPosition((offset.x / size.width).coerceIn(0f, 1f))
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    onPosition((change.position.x / size.width).coerceIn(0f, 1f))
                }
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(16.dp)
                .align(Alignment.Center)
                .clip(RoundedCornerShape(8.dp))
                .background(brush)
        )
        val half = with(LocalDensity.current) { (THUMB / 2).toPx() }
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset {
                    IntOffset(
                        ((position * width) - half)
                            .coerceIn(0f, width - half * 2)
                            .roundToInt(),
                        0
                    )
                }
                .size(THUMB)
                .clip(CircleShape)
                .background(Color.White)
                .border(2.dp, Color(0x66000000), CircleShape)
        )
    }
}

/**
 * The colours most people want, one tap away.
 *
 * The rails can reach any colour, which is the point of them, but "red" or
 * "blue" should not be a hunt along a gradient. These are the answers to
 * that, and the rails stay underneath for anyone who wants the one between.
 *
 * Deliberately not a closed set: picking one only moves the rails, so you
 * can land on a swatch and then nudge it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Swatches(selected: Int?, onPick: (Int) -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        // Four and four, rather than however many happen to fit before the
        // row runs out and leaves a stray pair underneath.
        maxItemsInEachRow = 4,
        modifier = Modifier.fillMaxWidth()
    ) {
        PALETTE.forEach { swatch ->
            val colour = Color(swatch)
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(colour)
                    .border(
                        width = if (selected == settled(swatch)) 3.dp else 1.dp,
                        color = if (selected == settled(swatch)) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            Color(0x22000000)
                        },
                        shape = CircleShape
                    )
                    .pointerInput(swatch) {
                        detectTapGestures { onPick(swatch) }
                    }
            )
        }
    }
}

/**
 * A swatch as it comes back out of the rails.
 *
 * Picking one writes hue, saturation and value and the colour is rebuilt
 * from those, which can shift a channel by one. Comparing the rebuilt value
 * is what makes the ring stay on the swatch you just pressed.
 */
private fun settled(argb: Int): Int {
    val parts = FloatArray(3)
    AndroidColor.colorToHSV(argb, parts)
    return hsv(parts[0], parts[1], parts[2]).toArgb()
}

/**
 * Eight, because they have to fit on one row at a reachable size, and a
 * second row of near-misses helps nobody.
 */
private val PALETTE = listOf(
    0xFFD64545.toInt(), // red
    0xFFE08A3C.toInt(), // orange
    0xFFD9B93C.toInt(), // yellow
    0xFF4C9A52.toInt(), // green
    0xFF3C9A8F.toInt(), // teal
    0xFF4C7DA8.toInt(), // blue
    0xFF7A5FA8.toInt(), // purple
    0xFFC25B8C.toInt()  // pink
)
