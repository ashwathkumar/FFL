package com.ashwath.ffl.widget

import androidx.glance.color.ColorProvider as dayNight
import androidx.glance.unit.ColorProvider
import com.ashwath.ffl.data.model.Tier
import com.ashwath.ffl.ui.theme.FloorDark
import com.ashwath.ffl.ui.theme.FloorLight
import com.ashwath.ffl.ui.theme.FocusDark
import com.ashwath.ffl.ui.theme.FocusLight
import com.ashwath.ffl.ui.theme.Ink
import com.ashwath.ffl.ui.theme.LaterDark
import com.ashwath.ffl.ui.theme.LaterLight
import com.ashwath.ffl.ui.theme.Mist
import com.ashwath.ffl.ui.theme.Paper
import com.ashwath.ffl.ui.theme.Slate

/**
 * The widget's colours, spelled out rather than taken from the system.
 *
 * Glance defaults to dynamic colour on 12 and up, which would let the wallpaper
 * reassign the three tier hues. They carry meaning here, so they are fixed.
 */
internal object WidgetPalette {
    val onSurface = dayNight(Ink, Paper)
    val muted = dayNight(Slate, Mist)
    val focus = dayNight(FocusLight, FocusDark)
    val floor = dayNight(FloorLight, FloorDark)
    val later = dayNight(LaterLight, LaterDark)

    fun accent(tier: Tier?): ColorProvider = when (tier) {
        Tier.FOCUS -> focus
        Tier.FLOOR -> floor
        Tier.LATER -> later
        null -> muted
    }
}
