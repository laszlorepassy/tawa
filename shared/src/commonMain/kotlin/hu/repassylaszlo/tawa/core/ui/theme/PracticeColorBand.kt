package hu.repassylaszlo.tawa.core.ui.theme

import androidx.compose.ui.graphics.Color

@Suppress("MagicNumber")
private val BandGround = Color(0xFF141416)

/** The least contrast of a custom colour against [BandGround]. */
internal const val CUSTOM_COLOR_FLOOR = 3.6

/**
 * The colour of [hue] as former versions let it be mixed: the pure one of the colour wheel, such as lemon yellow at 60 degrees. Only where that is
 * too dark to be seen on a dark ground, around blue, is it made lighter.
 */
fun customColor(hue: Float): Int {
    val pure = Hsv(hue, MAX_SATURATION, MAX_VALUE).toArgb()
    if (contrastRatio(Color(pure), BandGround) >= CUSTOM_COLOR_FLOOR) return pure
    return solveForContrast(hue, MAX_SATURATION, CUSTOM_COLOR_FLOOR, BandGround)
}

private const val MIN_VALUE = 0f
private const val MAX_VALUE = 1f
private const val MIN_SATURATION = 0f
private const val MAX_SATURATION = 1f

/** Bisection steps; more than enough for the width of one colour byte. */
private const val BISECTION_STEPS = 40

/** Solves for the argb at fixed [hue]/[saturation] whose contrast against [ground] equals [target]. */
internal fun solveForContrast(hue: Float, saturation: Float, target: Double, ground: Color): Int =
    if (ratioAt(hue, saturation, MAX_VALUE, ground) < target) {
        Hsv(hue, bisectSaturation(hue, saturation, target, ground), MAX_VALUE).toArgb()
    } else {
        Hsv(hue, saturation, bisectValue(hue, saturation, target, ground)).toArgb()
    }

private fun ratioAt(hue: Float, saturation: Float, value: Float, ground: Color): Double =
    contrastRatio(Color(Hsv(hue, saturation, value).toArgb()), ground)

/**
 * Contrast grows with `value`, so this bisects for the `value` whose contrast is [target]. [Hsv.toArgb] rounds to
 * bytes, so the last step takes whichever of the two bracketing values is closer.
 */
private fun bisectValue(hue: Float, saturation: Float, target: Double, ground: Color): Float {
    var low = MIN_VALUE
    var high = MAX_VALUE
    repeat(BISECTION_STEPS) {
        val mid = (low + high) / 2f
        if (ratioAt(hue, saturation, mid, ground) < target) low = mid else high = mid
    }
    return closerToTarget(low, high, target) { ratioAt(hue, saturation, it, ground) }
}

/**
 * At `value = 1f` contrast falls as `saturation` grows, so this bisects from [originalSaturation] toward `0f`, rounding
 * like [bisectValue].
 */
private fun bisectSaturation(hue: Float, originalSaturation: Float, target: Double, ground: Color): Float {
    var low = MIN_SATURATION
    var high = originalSaturation
    repeat(BISECTION_STEPS) {
        val mid = (low + high) / 2f
        if (ratioAt(hue, mid, MAX_VALUE, ground) < target) high = mid else low = mid
    }
    return closerToTarget(low, high, target) { ratioAt(hue, it, MAX_VALUE, ground) }
}

private inline fun closerToTarget(low: Float, high: Float, target: Double, ratioOf: (Float) -> Double): Float {
    val lowError = kotlin.math.abs(ratioOf(low) - target)
    val highError = kotlin.math.abs(ratioOf(high) - target)
    return if (lowError <= highError) low else high
}
