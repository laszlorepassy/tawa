package hu.repassylaszlo.tawa.core.ui.theme

import androidx.compose.ui.graphics.Color
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

// WCAG 2.1 relative luminance: sRGB gamma correction and the contrast ratio's offset.
private const val GAMMA_THRESHOLD = 0.04045
private const val GAMMA_LINEAR_DIVISOR = 12.92
private const val GAMMA_OFFSET = 0.055
private const val GAMMA_DIVISOR = 1.055
private const val GAMMA_EXPONENT = 2.4
private const val RED_WEIGHT = 0.2126
private const val GREEN_WEIGHT = 0.7152
private const val BLUE_WEIGHT = 0.0722
private const val LUMINANCE_OFFSET = 0.05

/** WCAG 2.1 relative luminance of [color], in `0.0..1.0`. */
internal fun relativeLuminance(color: Color): Double {
    fun channel(value: Float): Double {
        val v = value.toDouble()
        return if (v <= GAMMA_THRESHOLD) {
            v / GAMMA_LINEAR_DIVISOR
        } else {
            ((v + GAMMA_OFFSET) / GAMMA_DIVISOR).pow(GAMMA_EXPONENT)
        }
    }
    return RED_WEIGHT * channel(color.red) + GREEN_WEIGHT * channel(color.green) + BLUE_WEIGHT * channel(color.blue)
}

/** WCAG 2.1 contrast ratio between two colours, in `1.0..21.0`. Symmetric in its arguments. */
internal fun contrastRatio(a: Color, b: Color): Double {
    val la = relativeLuminance(a)
    val lb = relativeLuminance(b)
    return (max(la, lb) + LUMINANCE_OFFSET) / (min(la, lb) + LUMINANCE_OFFSET)
}

/** Black or white — whichever the WCAG 2.1 contrast ratio says is more legible on this exact colour. */
fun contrastingInk(argb: Int): Color {
    val fill = Color(argb)
    return if (contrastRatio(fill, Color.Black) >= contrastRatio(fill, Color.White)) Color.Black else Color.White
}

/** The ratio [contrastingInk] actually achieves on [argb]. Exposed for tests and for reporting. */
internal fun contrastingInkRatio(argb: Int): Double {
    val fill = Color(argb)
    return max(contrastRatio(fill, Color.Black), contrastRatio(fill, Color.White))
}
