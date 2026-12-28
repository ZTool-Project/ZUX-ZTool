package com.qimian233.ztool.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color

/** Fixed CGA 16-color palette for the Award CMOS Setup (1998) skin. */
object BiosColors {
    val Blue = Color(0xFF0000AA)
    val White = Color(0xFFFFFFFF)
    val Yellow = Color(0xFFFFFF55)
    val Red = Color(0xFFAA0000)
    val LightRed = Color(0xFFFF5555)
    val LightGray = Color(0xFFAAAAAA)
    val DarkGray = Color(0xFF555555)
    val Cyan = Color(0xFF55FFFF)
    val Green = Color(0xFF55FF55)
    val Black = Color(0xFF000000)
}

/** Builds the fixed CGA blue [ColorScheme] for [FrontendStyle.Bios]. */
internal fun buildBiosColorScheme(): ColorScheme = darkColorScheme(
    primary = BiosColors.Yellow,
    onPrimary = BiosColors.Blue,
    primaryContainer = BiosColors.Red,
    onPrimaryContainer = BiosColors.Yellow,
    inversePrimary = BiosColors.Blue,
    secondary = BiosColors.Yellow,
    onSecondary = BiosColors.Blue,
    secondaryContainer = BiosColors.Red,
    onSecondaryContainer = BiosColors.Yellow,
    tertiary = BiosColors.Cyan,
    onTertiary = BiosColors.Blue,
    tertiaryContainer = BiosColors.Blue,
    onTertiaryContainer = BiosColors.Cyan,
    background = BiosColors.Blue,
    onBackground = BiosColors.White,
    surface = BiosColors.Blue,
    onSurface = BiosColors.White,
    surfaceVariant = BiosColors.Blue,
    onSurfaceVariant = BiosColors.LightGray,
    surfaceDim = BiosColors.Blue,
    surfaceBright = BiosColors.Blue,
    surfaceContainerLowest = BiosColors.Blue,
    surfaceContainerLow = BiosColors.Blue,
    surfaceContainer = BiosColors.Blue,
    surfaceContainerHigh = BiosColors.Blue,
    surfaceContainerHighest = BiosColors.Blue,
    surfaceTint = BiosColors.Yellow,
    inverseSurface = BiosColors.LightGray,
    inverseOnSurface = BiosColors.Blue,
    outline = BiosColors.LightGray,
    outlineVariant = BiosColors.LightGray,
    scrim = BiosColors.Black,
    error = BiosColors.Red,
    onError = BiosColors.White,
    errorContainer = BiosColors.Red,
    onErrorContainer = BiosColors.Yellow
)

/** Builds the high-contrast CGA silver-gray [ColorScheme] for BIOS modal dialogs. */
internal fun buildBiosDialogColorScheme(): ColorScheme = darkColorScheme(
    primary = BiosColors.Blue,
    onPrimary = BiosColors.Yellow,
    primaryContainer = BiosColors.Red,
    onPrimaryContainer = BiosColors.Yellow,
    inversePrimary = BiosColors.Yellow,
    secondary = BiosColors.Blue,
    onSecondary = BiosColors.White,
    secondaryContainer = BiosColors.Blue,
    onSecondaryContainer = BiosColors.White,
    tertiary = BiosColors.Blue,
    onTertiary = BiosColors.White,
    tertiaryContainer = BiosColors.LightGray,
    onTertiaryContainer = BiosColors.Black,
    background = BiosColors.LightGray,
    onBackground = BiosColors.Black,
    surface = BiosColors.LightGray,
    onSurface = BiosColors.Blue,
    surfaceVariant = BiosColors.LightGray,
    onSurfaceVariant = BiosColors.Black,
    surfaceDim = BiosColors.LightGray,
    surfaceBright = BiosColors.LightGray,
    surfaceContainerLowest = BiosColors.LightGray,
    surfaceContainerLow = BiosColors.LightGray,
    surfaceContainer = BiosColors.LightGray,
    surfaceContainerHigh = BiosColors.LightGray,
    surfaceContainerHighest = BiosColors.LightGray,
    surfaceTint = BiosColors.Blue,
    inverseSurface = BiosColors.Blue,
    inverseOnSurface = BiosColors.White,
    outline = BiosColors.Black,
    outlineVariant = BiosColors.DarkGray,
    scrim = BiosColors.Black,
    error = BiosColors.Red,
    onError = BiosColors.White,
    errorContainer = BiosColors.Red,
    onErrorContainer = BiosColors.Yellow
)
