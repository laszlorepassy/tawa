package hu.repassylaszlo.tawa.core.ui.theme

import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ContrastingInkTest {
    @Test
    fun `a light swatch takes a dark tick`() {
        assertEquals(Color.Black, contrastingInk(0xFFFFEB3B.toInt()), "Yellow 500 is light; the tick must be black")
        assertEquals(Color.Black, contrastingInk(0xFFFFFFFF.toInt()), "white must take a black tick")
    }

    @Test
    fun `a dark swatch takes a light tick`() {
        assertEquals(Color.White, contrastingInk(0xFF1A237E.toInt()), "Indigo 900 is dark; the tick must be white")
        assertEquals(Color.White, contrastingInk(0xFF000000.toInt()), "black must take a white tick")
    }

    @Test
    fun `every offered preset is light enough to take a black tick`() {
        PracticePalette.ARGB.forEach { argb ->
            assertEquals(Color.Black, contrastingInk(argb), "0x%08X unexpectedly needs a white tick".format(argb))
        }
    }

    @Test
    fun `every offered preset clears the text floor for its tick`() {
        PracticePalette.ORDERED.forEach { practiceColor ->
            val ratio = contrastingInkRatio(practiceColor.argb)
            assertTrue(
                ratio >= TEXT_FLOOR,
                "${practiceColor.name}'s tick measured %.2f:1, below the required %.2f:1".format(ratio, TEXT_FLOOR),
            )
        }
    }

    @Test
    fun `no colour in the sRGB cube can push the tick below the guaranteed floor`() {
        val channel = 0..CHANNEL_MAX step CHANNEL_STEP
        val swept = channel.flatMap { r ->
            channel.flatMap { g -> channel.map { b -> OPAQUE or (r shl RED_SHIFT) or (g shl GREEN_SHIFT) or b } }
        }
        val (worstArgb, worstRatio) = swept.map { it to contrastingInkRatio(it) }.minBy { it.second }
        assertTrue(
            worstRatio >= GUARANTEED_FLOOR,
            (
                "the worst colour swept, 0x%08X, measured %.3f:1 against its own tick, " +
                    "below the %.2f:1 this rule guarantees"
                ).format(worstArgb, worstRatio, GUARANTEED_FLOOR),
        )
    }

    @Test
    fun `the guaranteed floor clears WCAG's non-text floor`() {
        assertTrue(GUARANTEED_FLOOR >= NON_TEXT_FLOOR, "the guaranteed tick floor must clear SC 1.4.11's 3:1")
    }

    private companion object {
        /** WCAG 2.1 SC 1.4.3, the floor for body text. */
        const val TEXT_FLOOR = 4.5

        /** WCAG 2.1 SC 1.4.11 Non-text Contrast. */
        const val NON_TEXT_FLOOR = 3.0

        /**
         * `sqrt(1.05 * 0.05) / 0.05`, the worst ratio "black or white, whichever is better" can produce on any
         * colour at all. See `contrastingInk`'s KDoc for the derivation.
         */
        const val GUARANTEED_FLOOR = 4.58

        const val CHANNEL_MAX = 255
        const val CHANNEL_STEP = 17
        const val OPAQUE = 0xFF shl 24
        const val RED_SHIFT = 16
        const val GREEN_SHIFT = 8
    }
}
