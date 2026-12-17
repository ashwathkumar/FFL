package com.ashwath.ffl.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import android.graphics.Color as AndroidColor

/**
 * How a list's colour is rendered, light theme and dark.
 *
 * One colour is stored, not two, because asking anyone to pick the same list
 * twice is absurd. The pair comes out of it here instead: the hue you chose
 * is kept and the lightness is pinned to a band the current theme can show,
 * so a pale yellow picked in daylight still reads at night and a deep navy
 * still reads at noon.
 *
 * It is also why the colour only ever fills a chip. Pinned like this it
 * cannot reach the contrast of a tier accent or of the one red this app
 * spends on destructive things, so a list called Fire Safety cannot end up
 * looking like a delete button.
 */
data class ListChip(val container: Color, val content: Color)

@Composable
@ReadOnlyComposable
fun listChipOf(argb: Int?): ListChip {
    val scheme = MaterialTheme.colorScheme
    if (argb == null) {
        return ListChip(scheme.surfaceVariant, scheme.onSurfaceVariant)
    }
    // Luminance of the scheme's own surface is a more reliable read than a
    // flag threaded down from the theme, and it stays right if the palette
    // is ever retuned.
    val dark = scheme.surface.luminance() < 0.5f
    val hsv = FloatArray(3)
    AndroidColor.colorToHSV(argb, hsv)
    val hue = hsv[0]
    val sat = hsv[1]
    return if (dark) {
        ListChip(
            container = hsv(hue, sat * 0.60f, 0.32f),
            content = hsv(hue, sat * 0.40f, 0.94f)
        )
    } else {
        ListChip(
            container = hsv(hue, sat * 0.26f, 0.96f),
            content = hsv(hue, sat * 0.95f, 0.44f)
        )
    }
}

/** The colour as picked, for the swatch in the picker itself. */
fun swatchOf(argb: Int?): Color? = argb?.let { Color(it) }

internal fun hsv(hue: Float, saturation: Float, value: Float): Color =
    Color(
        AndroidColor.HSVToColor(
            floatArrayOf(
                hue.coerceIn(0f, 360f),
                saturation.coerceIn(0f, 1f),
                value.coerceIn(0f, 1f)
            )
        )
    )

private fun Color.luminance(): Float = 0.299f * red + 0.587f * green + 0.114f * blue
