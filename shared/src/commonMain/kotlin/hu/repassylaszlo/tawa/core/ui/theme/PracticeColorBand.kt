package hu.repassylaszlo.tawa.core.ui.theme

import androidx.compose.ui.graphics.Color

@Suppress("MagicNumber")
private val BandGround = Color(0xFF141416)

/** The darkest contrast [practiceBandColor] will produce against [BandGround]. */
internal const val PRACTICE_BAND_FLOOR = 3.6

/**
 * The lightest contrast [practiceBandColor] will produce against [BandGround]: a little above the lightest preset
 * ([PracticeColor.LIME], 8.37:1).
 */
internal const val PRACTICE_BAND_CEILING = 9.0

private const val MIN_POSITION = 0f
private const val MAX_POSITION = 1f

/**
 * The colour at [hue] and [saturation] whose contrast against [BandGround] is at [bandPosition] between
 * [PRACTICE_BAND_FLOOR] and [PRACTICE_BAND_CEILING]. The custom colour picker's third slider, so every colour it offers
 * is legible.
 */
fun practiceBandColor(hue: Float, saturation: Float, bandPosition: Float): Int {
    val clamped = bandPosition.coerceIn(MIN_POSITION, MAX_POSITION)
    val target = PRACTICE_BAND_FLOOR + clamped * (PRACTICE_BAND_CEILING - PRACTICE_BAND_FLOOR)
    return solveForContrast(hue, saturation, target, BandGround)
}

/** The slider position that gives a colour back. */
fun practiceBandPositionOf(argb: Int): Float {
    val ratio = contrastRatio(Color(argb), BandGround)
    val position = (ratio - PRACTICE_BAND_FLOOR) / (PRACTICE_BAND_CEILING - PRACTICE_BAND_FLOOR)
    return position.toFloat().coerceIn(MIN_POSITION, MAX_POSITION)
}

private const val MIN_VALUE = 0f
private const val MAX_VALUE = 1f
private const val MIN_SATURATION = 0f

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
