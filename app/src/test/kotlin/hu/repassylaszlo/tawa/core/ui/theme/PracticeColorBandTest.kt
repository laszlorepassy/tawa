package hu.repassylaszlo.tawa.core.ui.theme

import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private val GROUND = Color(0xFF141416)

class PracticeColorBandTest {
    @Test
    fun `practiceBandColor spans the whole band for saturated red`() =
        assertBandBoundary(hue = 12f, saturation = 1f)

    @Test
    fun `practiceBandColor spans the whole band for saturated blue`() =
        assertBandBoundary(hue = 212f, saturation = 1f)

    @Test
    fun `practiceBandColor spans the whole band for saturated green`() =
        assertBandBoundary(hue = 120f, saturation = 1f)

    @Test
    fun `practiceBandColor spans the whole band for yellow`() =
        assertBandBoundary(hue = 50f, saturation = 1f)

    @Test
    fun `practiceBandColor spans the whole band for pure grey`() =
        assertBandBoundary(hue = 0f, saturation = 0f)

    @Test
    fun `every custom colour clears 3 to 1 on every surface and stays under the ceiling`() {
        val surfaces = listOf(GROUND, DarkColors.background, DarkColors.surfaceContainer)
        val samples = (0 until HUE_STEPS).flatMap { hueStep ->
            (0..SAT_STEPS).flatMap { satStep ->
                listOf(0f, 0.1f, 0.5f, 1f).map { position ->
                    Triple(hueStep * FULL_TURN / HUE_STEPS, satStep.toFloat() / SAT_STEPS, position)
                }
            }
        }
        samples.forEach { (hue, saturation, position) ->
            val color = Color(practiceBandColor(hue, saturation, position))
            surfaces.forEach { surface ->
                val ratio = contrastRatio(color, surface)
                assertTrue(
                    ratio >= NON_TEXT_FLOOR,
                    "hue=$hue sat=$saturation pos=$position measured %.3f:1 on $surface".format(ratio),
                )
            }
            val onBackground = contrastRatio(color, GROUND)
            assertTrue(
                onBackground <= PRACTICE_BAND_CEILING + RATIO_TOLERANCE,
                "hue=$hue sat=$saturation pos=$position measured %.3f:1, above the ceiling"
                    .format(onBackground),
            )
        }
    }

    /** Otherwise editing a preset would snap its slider to an end. */
    @Test
    fun `every preset sits inside the custom band`() {
        PracticePalette.ORDERED.forEach { practiceColor ->
            val ratio = contrastRatio(Color(practiceColor.argb), GROUND)
            assertTrue(
                ratio in PRACTICE_BAND_FLOOR..PRACTICE_BAND_CEILING,
                "${practiceColor.name} measured %.2f:1, outside the custom band".format(ratio),
            )
        }
    }

    @Test
    fun `practiceBandColor sweep has no dead zone`() {
        assertDistinctSweep(hue = 12f, saturation = 1f)
        assertDistinctSweep(hue = 212f, saturation = 1f)
    }

    @Test
    fun `practiceBandColor round-trips through practiceBandPositionOf for every preset`() {
        PracticePalette.ORDERED.forEach { practiceColor ->
            val hsv = hsvOf(practiceColor.argb)
            val reconstructed = practiceBandColor(hsv.hue, hsv.saturation, practiceBandPositionOf(practiceColor.argb))

            val originalRatio = contrastRatio(Color(practiceColor.argb), GROUND)
            val reconstructedRatio = contrastRatio(Color(reconstructed), GROUND)

            assertTrue(
                kotlin.math.abs(originalRatio - reconstructedRatio) <= ROUND_TRIP_RATIO_TOLERANCE,
                "${practiceColor.name}: reconstructed %.3f:1, the preset measures %.3f:1"
                    .format(reconstructedRatio, originalRatio),
            )
        }
    }

    @Test
    fun `practiceBandPositionOf coerces pure black to 0 and pure white to 1`() {
        assertEquals(0f, practiceBandPositionOf(OPAQUE or 0x000000))
        assertEquals(1f, practiceBandPositionOf(OPAQUE or 0xFFFFFF))
    }

    private fun assertBandBoundary(hue: Float, saturation: Float) {
        val floorRatio = contrastRatio(Color(practiceBandColor(hue, saturation, 0f)), GROUND)
        val ceilingRatio = contrastRatio(Color(practiceBandColor(hue, saturation, 1f)), GROUND)

        assertTrue(
            kotlin.math.abs(floorRatio - PRACTICE_BAND_FLOOR) <= RATIO_TOLERANCE,
            "hue=$hue sat=$saturation at position 0f measured %.3f:1, expected close to $PRACTICE_BAND_FLOOR:1"
                .format(floorRatio),
        )
        assertTrue(
            kotlin.math.abs(ceilingRatio - PRACTICE_BAND_CEILING) <= RATIO_TOLERANCE,
            "hue=$hue sat=$saturation at position 1f measured %.3f:1, expected close to $PRACTICE_BAND_CEILING:1"
                .format(ceilingRatio),
        )
    }

    private fun assertDistinctSweep(hue: Float, saturation: Float) {
        val results = (0..SWEEP_STEPS).map { step -> practiceBandColor(hue, saturation, step.toFloat() / SWEEP_STEPS) }
        val distinctCount = results.toSet().size
        assertTrue(
            distinctCount >= MIN_DISTINCT_SWEEP_COUNT,
            "hue=$hue sat=$saturation produced only $distinctCount distinct colours " +
                "across ${SWEEP_STEPS + 1} positions",
        )
    }

    private companion object {
        const val OPAQUE = 0xFF shl 24

        /** WCAG 2.1 SC 1.4.11, non-text contrast. */
        const val NON_TEXT_FLOOR = 3.0

        /** 8-bit rounding slack around a solved target ratio. */
        const val RATIO_TOLERANCE = 0.1

        const val HUE_STEPS = 24
        const val SAT_STEPS = 4
        const val FULL_TURN = 360f

        /** 101 positions (`0f` to `1f` in steps of `0.01`), matching the slider's own resolution. */
        const val SWEEP_STEPS = 100

        /** 8-bit rounding may merge a few neighbouring positions. */
        const val MIN_DISTINCT_SWEEP_COUNT = 60

        const val ROUND_TRIP_RATIO_TOLERANCE = 0.2
    }
}
