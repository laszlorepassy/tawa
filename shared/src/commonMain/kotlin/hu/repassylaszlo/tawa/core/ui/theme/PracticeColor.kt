package hu.repassylaszlo.tawa.core.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/** What WCAG 2.1 asks of a graphic that has to be told from its ground. */
internal const val GRAPHIC_CONTRAST = 3.0

/** The presets are mid-tones chosen on black; on a light ground they are darkened by this much. */
private const val LIGHT_GROUND_VALUE = 0.72f
private const val MIDDLE_LUMINANCE = 0.18
private const val LUMINANCE_OFFSET = 0.05

/** A practice's stored colour as it is painted on the present theme. The stored value never changes. */
@Composable
fun practiceColor(argb: Int): Color {
    val ground = MaterialTheme.colorScheme.surfaceContainer
    return remember(argb, ground) { practiceColorOn(argb, ground) }
}

/** How far a practice's colour goes to black where it fills a large part of a dark screen. */
private const val DARK_FILL = 0.45f

/** A practice's stored colour as a background; what is on it is in its [contrastingInk]. */
@Composable
fun practiceFill(argb: Int): Color {
    val isDark = relativeLuminance(MaterialTheme.colorScheme.surface) <= MIDDLE_LUMINANCE
    return if (isDark) lerp(Color(argb), Color.Black, DARK_FILL) else Color(argb)
}

/** [argb] on [ground]: the same hue, moved darker or lighter until it keeps [GRAPHIC_CONTRAST]. */
internal fun practiceColorOn(argb: Int, ground: Color): Color {
    val stored = hsvOf(argb)
    val groundLuminance = relativeLuminance(ground)
    val onLight = groundLuminance > MIDDLE_LUMINANCE
    val painted = if (onLight) stored.copy(value = stored.value * LIGHT_GROUND_VALUE) else stored
    val color = Color(painted.toArgb())
    if (contrastRatio(color, ground) >= GRAPHIC_CONTRAST) return color
    // A little over the floor, because the solved colour is rounded to bytes.
    val floor = GRAPHIC_CONTRAST * ROUNDING_MARGIN
    val solved = if (onLight) {
        // The solver brightens away from a dark ground, so the wanted luminance is put against black.
        val luminance = (groundLuminance + LUMINANCE_OFFSET) / floor
        solveForContrast(stored.hue, stored.saturation, luminance / LUMINANCE_OFFSET, Color.Black)
    } else {
        solveForContrast(stored.hue, stored.saturation, floor, ground)
    }
    return Color(solved)
}

private const val ROUNDING_MARGIN = 1.03
