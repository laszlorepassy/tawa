package hu.repassylaszlo.tawa.core.ui.theme

import androidx.compose.ui.graphics.Color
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
        for (hue in 0 until 360) {
            val argb = customColor(hue.toFloat())
            val ratio = contrastRatio(Color(argb), GROUND)
            assertTrue(ratio >= CUSTOM_COLOR_FLOOR - RATIO_TOLERANCE, "hue $hue measured %.3f:1".format(ratio))
            assertEquals(Color(argb), practiceColorOn(argb, DarkColors.surfaceContainer), "hue $hue")
        }
    }

    private companion object {
        const val BLUE = 240f
        const val HUE_TOLERANCE = 1f

        /** 8-bit rounding slack around a solved target ratio. */
        const val RATIO_TOLERANCE = 0.1
    }
}
