package hu.repassylaszlo.tawa.core.ui.theme

import androidx.compose.ui.graphics.Color
import kotlin.math.cbrt
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PracticePaletteTest {
    @Test
    fun `the palette offers thirty-two distinct colours`() {
        assertEquals(PALETTE_SIZE, PracticePalette.ARGB.size, "the palette is exactly thirty-two muted presets")
        assertEquals(
            PracticePalette.ARGB.size,
            PracticePalette.ARGB.toSet().size,
            "two families resolved to the same value, so the grid would show a duplicate circle",
        )
    }

    /** No two swatches anywhere in the palette may read as one colour with two names. */
    @Test
    fun `no two offered colours read as one colour`() {
        var worst = Double.MAX_VALUE
        var worstPair = ""
        PracticePalette.ORDERED.forEachIndexed { i, a ->
            PracticePalette.ORDERED.drop(i + 1).forEach { b ->
                val delta = deltaE(a.argb, b.argb)
                if (delta < worst) {
                    worst = delta
                    worstPair = "${a.name}/${b.name}"
                }
            }
        }
        assertTrue(
            worst >= GLOBAL_SEPARATION_FLOOR,
            "$worstPair measured ΔE %.1f, below the %.1f floor — those two read as one colour with two names"
                .format(worst, GLOBAL_SEPARATION_FLOOR),
        )
    }

    @Test
    fun `the grid is four rows of eight with every colour once`() {
        assertEquals(List(GRID_ROWS) { SWATCHES_PER_ROW }, PracticePalette.ROWS.map { it.size })
        assertEquals(PracticeColor.entries.toSet(), PracticePalette.ORDERED.toSet())
    }

    @Test
    fun `every preset is fully opaque`() {
        PracticePalette.ORDERED.forEach { practiceColor ->
            assertEquals(
                OPAQUE_ALPHA,
                practiceColor.argb ushr ALPHA_SHIFT,
                "${practiceColor.name} is not opaque; a translucent identity colour reads differently on every surface",
            )
        }
    }

    /** The dot is drawn on each of these surfaces. */
    @Test
    fun `every preset clears the non-text floor on every surface`() {
        val surfaces = mapOf(
            "Background" to DarkColors.background,
            "Surface" to DarkColors.surfaceContainer,
            "SurfaceRaised" to DarkColors.surfaceContainerHigh,
        )
        PracticePalette.ORDERED.forEach { practiceColor ->
            surfaces.forEach { (name, surface) ->
                val ratio = contrastRatio(Color(practiceColor.argb), surface)
                assertTrue(
                    ratio >= NON_TEXT_FLOOR,
                    "${practiceColor.name} measured %.2f:1 on $name, below the 3:1 non-text floor".format(ratio),
                )
            }
        }
    }

    @Test
    fun `every preset stays under the muted ceiling`() {
        PracticePalette.ORDERED.forEach { practiceColor ->
            val ratio = contrastRatio(Color(practiceColor.argb), DarkColors.background)
            assertTrue(
                ratio <= MUTED_CEILING,
                "${practiceColor.name} measured %.2f:1, above the %.1f:1 muted ceiling".format(ratio, MUTED_CEILING),
            )
        }
    }

    @Test
    fun `contains distinguishes a preset from a custom colour`() {
        assertTrue(PracticePalette.contains(PracticePalette.DEFAULT))
        assertFalse(
            PracticePalette.contains(RETIRED_PASTEL_RED),
            "a colour from the retired six must read as custom, not as a preset",
        )
        assertFalse(
            PracticePalette.contains(RETIRED_LEGIBLE_BAND_GREEN),
            "a colour from the retired 21 must read as custom, not as a preset",
        )
    }

    @Test
    fun `the default is a preset`() {
        assertTrue(PracticePalette.contains(PracticePalette.DEFAULT), "the default must be a real preset")
    }

    private fun deltaE(argbA: Int, argbB: Int): Double {
        val (l1, a1, b1) = lab(argbA)
        val (l2, a2, b2) = lab(argbB)
        return sqrt((l1 - l2) * (l1 - l2) + (a1 - a2) * (a1 - a2) + (b1 - b2) * (b1 - b2))
    }

    private fun lab(argb: Int): Triple<Double, Double, Double> {
        val color = Color(argb)
        val r = linear(color.red)
        val g = linear(color.green)
        val b = linear(color.blue)
        val x = (X_R * r + X_G * g + X_B * b) / WHITE_X
        val y = Y_R * r + Y_G * g + Y_B * b
        val z = (Z_R * r + Z_G * g + Z_B * b) / WHITE_Z
        val fx = pivot(x)
        val fy = pivot(y)
        val fz = pivot(z)
        return Triple(LAB_L_SCALE * fy - LAB_L_OFFSET, LAB_A_SCALE * (fx - fy), LAB_B_SCALE * (fy - fz))
    }

    private fun linear(channel: Float): Double {
        val v = channel.toDouble()
        return if (v <= GAMMA_THRESHOLD) v / GAMMA_LINEAR_DIVISOR else ((v + GAMMA_OFFSET) / GAMMA_DIVISOR).pow()
    }

    private fun Double.pow(): Double = Math.pow(this, GAMMA_EXPONENT)

    private fun pivot(t: Double): Double =
        if (t > LAB_EPSILON) cbrt(t) else LAB_KAPPA * t + LAB_PIVOT_OFFSET

    private companion object {
        const val PALETTE_SIZE = 32

        /** The same as `PracticeColorPicker`'s `SWATCHES_PER_ROW`. */
        const val SWATCHES_PER_ROW = 8
        const val GRID_ROWS = 4

        /** CIE76 distance that is clearly different at a glance. */
        const val GLOBAL_SEPARATION_FLOOR = 10.0

        /** WCAG 2.1 SC 1.4.11, non-text contrast. */
        const val NON_TEXT_FLOOR = 3.0

        /** A little above the lightest preset ([PracticeColor.LIME], 8.37:1). */
        const val MUTED_CEILING = 9.0

        const val RETIRED_PASTEL_RED = 0xFFFF9FA8.toInt()

        const val RETIRED_LEGIBLE_BAND_GREEN = 0xFF4CAF50.toInt()

        const val OPAQUE_ALPHA = 0xFF
        const val ALPHA_SHIFT = 24

        // sRGB -> linear, then linear RGB -> CIE XYZ, then XYZ -> Lab.
        const val GAMMA_THRESHOLD = 0.04045
        const val GAMMA_LINEAR_DIVISOR = 12.92
        const val GAMMA_OFFSET = 0.055
        const val GAMMA_DIVISOR = 1.055
        const val GAMMA_EXPONENT = 2.4
        const val X_R = 0.4124
        const val X_G = 0.3576
        const val X_B = 0.1805
        const val Y_R = 0.2126
        const val Y_G = 0.7152
        const val Y_B = 0.0722
        const val Z_R = 0.0193
        const val Z_G = 0.1192
        const val Z_B = 0.9505
        const val WHITE_X = 0.95047
        const val WHITE_Z = 1.08883
        const val LAB_EPSILON = 0.008856
        const val LAB_KAPPA = 7.787
        const val LAB_PIVOT_OFFSET = 16.0 / 116.0
        const val LAB_L_SCALE = 116.0
        const val LAB_L_OFFSET = 16.0
        const val LAB_A_SCALE = 500.0
        const val LAB_B_SCALE = 200.0
    }
}
