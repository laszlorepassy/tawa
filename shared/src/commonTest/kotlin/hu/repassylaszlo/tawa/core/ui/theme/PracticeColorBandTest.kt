package hu.repassylaszlo.tawa.core.ui.theme

import androidx.compose.ui.graphics.Color
import hu.repassylaszlo.tawa.practice.FULL_TURN_DEGREES
import hu.repassylaszlo.tawa.practice.SPECTRUM_STOPS
import hu.repassylaszlo.tawa.practice.hueSpectrumOn
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private val GROUND = Color(0xFF141416)

class PracticeColorBandTest {
    @Test
    fun `lemon yellow and the other pure colours can be chosen`() {
        mapOf(0f to 0xFFFF0000, 60f to 0xFFFFFF00, 120f to 0xFF00FF00, 180f to 0xFF00FFFF, 300f to 0xFFFF00FF)
            .forEach { (hue, argb) -> assertEquals(argb.toInt(), customColor(hue), "hue $hue") }
    }

    @Test
    fun `a blue is only made lighter`() {
        val blue = hsvOf(customColor(BLUE))
        assertEquals(BLUE, blue.hue, HUE_TOLERANCE)
        assertEquals(1f, blue.value)
    }

    @Test
    fun `every custom colour can be seen on a dark ground and is painted there as it is`() {
        for (hue in 0 until FULL_TURN_DEGREES.toInt()) {
            val argb = customColor(hue.toFloat())
            val ratio = contrastRatio(Color(argb), GROUND)
            assertTrue(ratio >= CUSTOM_COLOR_FLOOR - RATIO_TOLERANCE, "hue $hue measured %.3f:1".format(ratio))
            assertEquals(Color(argb), practiceColorOn(argb, DarkColors.surfaceContainer), "hue $hue")
        }
    }

    /** A gradient is a straight line between its stops, so the colours between two have to be close to it. */
    @Test
    fun `the strip shows the colour each place of the slider gives`() {
        for (scheme in listOf(LightColors, DarkColors)) {
            val stops = hueSpectrumOn(scheme.surfaceContainer)
            assertEquals(stops.first(), stops.last())
            for (step in 0 until SPECTRUM_STOPS * STEPS_BETWEEN) {
                val place = step.toFloat() / STEPS_BETWEEN
                val index = place.toInt()
                val hue = place * FULL_TURN_DEGREES / SPECTRUM_STOPS
                val given = practiceColorOn(customColor(hue), scheme.surfaceContainer)
                val from = stops[index]
                val to = stops[index + 1]
                fun off(channel: (Color) -> Float) =
                    abs(channel(from) + (channel(to) - channel(from)) * (place - index) - channel(given))
                val worst = maxOf(off { it.red }, off { it.green }, off { it.blue })
                assertTrue(worst <= CHANNEL_TOLERANCE, "at hue $hue the strip is off by $worst")
            }
        }
    }

    private companion object {
        const val BLUE = 240f
        const val HUE_TOLERANCE = 1f

        /** 8-bit rounding slack around a solved target ratio. */
        const val RATIO_TOLERANCE = 0.1
        const val STEPS_BETWEEN = 5

        /** Too small to be seen. */
        const val CHANNEL_TOLERANCE = 0.03f
    }
}
