@file:Suppress("MagicNumber") // the colour values themselves

package hu.repassylaszlo.tawa.core.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * The two Material 3 colour schemes, built from one dark green (hue 152 in CIE LCh) with the tones Material
 * gives each role; the light primary is a little darker than usual.
 */

internal val LightColors = lightColorScheme(
    primary = Color(0xFF00582D),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFA5F4BD),
    onPrimaryContainer = Color(0xFF00391B),
    inversePrimary = Color(0xFF89D7A2),
    secondary = Color(0xFF45604D),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCCEAD4),
    onSecondaryContainer = Color(0xFF213A29),
    tertiary = Color(0xFF02636D),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFA4EFFA),
    onTertiaryContainer = Color(0xFF003B42),
    background = Color(0xFFF2FCF5),
    onBackground = Color(0xFF161D18),
    surface = Color(0xFFF2FCF5),
    onSurface = Color(0xFF161D18),
    surfaceVariant = Color(0xFFD6E7DA),
    onSurfaceVariant = Color(0xFF3C4A40),
    surfaceTint = Color(0xFF00582D),
    inverseSurface = Color(0xFF2B322D),
    inverseOnSurface = Color(0xFFEAF3EC),
    error = Color(0xFFC0000A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEDBD2),
    onErrorContainer = Color(0xFF680300),
    outline = Color(0xFF67766B),
    outlineVariant = Color(0xFFBACBBE),
    scrim = Color(0xFF000100),
    surfaceBright = Color(0xFFF2FCF5),
    surfaceDim = Color(0xFFD3DCD5),
    surfaceContainer = Color(0xFFE7F0E9),
    surfaceContainerHigh = Color(0xFFE1EAE3),
    surfaceContainerHighest = Color(0xFFDBE5DE),
    surfaceContainerLow = Color(0xFFECF6EF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
)

internal val DarkColors = darkColorScheme(
    primary = Color(0xFF89D7A2),
    onPrimary = Color(0xFF00391B),
    primaryContainer = Color(0xFF00522A),
    onPrimaryContainer = Color(0xFFA5F4BD),
    inversePrimary = Color(0xFF00582D),
    secondary = Color(0xFFB0CEB8),
    onSecondary = Color(0xFF1D3625),
    secondaryContainer = Color(0xFF334C3B),
    onSecondaryContainer = Color(0xFFCCEAD4),
    tertiary = Color(0xFF88D2DD),
    onTertiary = Color(0xFF00363D),
    tertiaryContainer = Color(0xFF014F57),
    onTertiaryContainer = Color(0xFFA4EFFA),
    background = Color(0xFF0D150F),
    onBackground = Color(0xFFDBE5DE),
    surface = Color(0xFF0D150F),
    onSurface = Color(0xFFDBE5DE),
    surfaceVariant = Color(0xFF3C4A40),
    onSurfaceVariant = Color(0xFFBACBBE),
    surfaceTint = Color(0xFF89D7A2),
    inverseSurface = Color(0xFFDBE5DE),
    inverseOnSurface = Color(0xFF2B322D),
    error = Color(0xFFFFB4A4),
    onError = Color(0xFF680300),
    errorContainer = Color(0xFF940004),
    onErrorContainer = Color(0xFFFEDBD2),
    outline = Color(0xFF859589),
    outlineVariant = Color(0xFF3C4A40),
    scrim = Color(0xFF000100),
    surfaceBright = Color(0xFF343B35),
    surfaceDim = Color(0xFF0D150F),
    surfaceContainer = Color(0xFF1A211C),
    surfaceContainerHigh = Color(0xFF252C26),
    surfaceContainerHighest = Color(0xFF2F3631),
    surfaceContainerLow = Color(0xFF161D18),
    surfaceContainerLowest = Color(0xFF061109),
)
