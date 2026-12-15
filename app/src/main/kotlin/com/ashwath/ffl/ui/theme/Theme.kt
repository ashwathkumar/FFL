package com.ashwath.ffl.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.ashwath.ffl.data.model.Tier

/** The three tier colours, resolved for the current light/dark scheme. */
@Immutable
data class TierColors(
    val focus: Color,
    val focusContainer: Color,
    val floor: Color,
    val floorContainer: Color,
    val later: Color,
    val laterContainer: Color
) {
    fun accent(tier: Tier): Color = when (tier) {
        Tier.FOCUS -> focus
        Tier.FLOOR -> floor
        Tier.LATER -> later
    }

    fun container(tier: Tier): Color = when (tier) {
        Tier.FOCUS -> focusContainer
        Tier.FLOOR -> floorContainer
        Tier.LATER -> laterContainer
    }
}

private val LightTierColors = TierColors(
    focus = FocusLight,
    focusContainer = FocusLightContainer,
    floor = FloorLight,
    floorContainer = FloorLightContainer,
    later = LaterLight,
    laterContainer = LaterLightContainer
)

private val DarkTierColors = TierColors(
    focus = FocusDark,
    focusContainer = FocusDarkContainer,
    floor = FloorDark,
    floorContainer = FloorDarkContainer,
    later = LaterDark,
    laterContainer = LaterDarkContainer
)

val LocalTierColors = staticCompositionLocalOf { LightTierColors }

private val LightScheme = lightColorScheme(
    primary = FloorLight,
    onPrimary = Color.White,
    primaryContainer = FloorLightContainer,
    onPrimaryContainer = Ink,
    secondary = FocusLight,
    onSecondary = Color.White,
    secondaryContainer = FocusLightContainer,
    onSecondaryContainer = Ink,
    background = Paper,
    onBackground = Ink,
    surface = Paper,
    onSurface = Ink,
    surfaceVariant = PaperSunk,
    onSurfaceVariant = Slate,
    outline = Color(0xFFC9C6C0),
    outlineVariant = Color(0xFFE2DFD9),
    // Material's baseline containers are purple-tinted; these keep the warm
    // neutral through nav bars, dialogs and sheets.
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF7F5F1),
    surfaceContainer = PaperSunk,
    surfaceContainerHigh = Color(0xFFEDEAE5),
    surfaceContainerHighest = Color(0xFFE6E3DC)
)

private val DarkScheme = darkColorScheme(
    primary = FloorDark,
    onPrimary = Ink,
    primaryContainer = FloorDarkContainer,
    onPrimaryContainer = Paper,
    secondary = FocusDark,
    onSecondary = Ink,
    secondaryContainer = FocusDarkContainer,
    onSecondaryContainer = Paper,
    background = Ink,
    onBackground = Paper,
    surface = Ink,
    onSurface = Paper,
    surfaceVariant = InkSoft,
    onSurfaceVariant = Mist,
    outline = Color(0xFF494C52),
    outlineVariant = Color(0xFF33363B),
    surfaceContainerLowest = Color(0xFF121315),
    surfaceContainerLow = Color(0xFF1F2124),
    surfaceContainer = InkSoft,
    surfaceContainerHigh = Color(0xFF34373B),
    surfaceContainerHighest = Color(0xFF3E4147)
)

/**
 * Deliberately no dynamic colour. The three tiers carry meaning, so they cannot
 * be reassigned by the system wallpaper without the app losing its grammar.
 */
@Composable
fun FflTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val tierColors = if (darkTheme) DarkTierColors else LightTierColors
    CompositionLocalProvider(LocalTierColors provides tierColors) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkScheme else LightScheme,
            typography = FflTypography,
            content = content
        )
    }
}
