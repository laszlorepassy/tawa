package hu.repassylaszlo.tawa.core.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertTrue
import org.junit.Test

private const val TEXT_CONTRAST = 4.5
private const val HUES = 360

/** That of the card of a mantra. */
private const val CARD_TINT = 0.18f

/** The app's own colour schemes stay readable, and so does every practice colour on either of them. */
class GreenSchemeTest {
    private val schemes = mapOf("light" to LightColors, "dark" to DarkColors)

    @Test
    fun `text is readable on every ground it is drawn on`() {
        schemes.forEach { (name, scheme) ->
            scheme.textPairs().forEachIndexed { index, (text, ground) ->
                val ratio = contrastRatio(text, ground)
                assertTrue("$name pair $index is only $ratio:1", ratio >= TEXT_CONTRAST)
            }
        }
    }

    @Test
    fun `every practice colour can be seen on both schemes`() {
        val customs = (0 until HUES).map { customColor(it.toFloat()) }
        val extremes = listOf(0xFF000000.toInt(), 0xFFFFFFFF.toInt())
        schemes.forEach { (name, scheme) ->
            (PracticePalette.ARGB + customs + extremes).forEach { argb ->
                listOf(scheme.surface, scheme.surfaceContainer).forEach { ground ->
                    val ratio = contrastRatio(practiceColorOn(argb, scheme.surfaceContainer), ground)
                    assertTrue("%08X on $name is only $ratio:1".format(argb), ratio >= GRAPHIC_CONTRAST)
                }
            }
        }
    }

    @Test
    fun `text is readable on a card and a button of any custom colour`() {
        schemes.forEach { (name, scheme) ->
            (0 until HUES).forEach { hue ->
                val color = practiceColorOn(customColor(hue.toFloat()), scheme.surfaceContainer)
                val card = color.copy(alpha = CARD_TINT).compositeOver(scheme.surfaceContainer)
                listOf(scheme.onSurface, scheme.onSurfaceVariant).forEach { text ->
                    val ratio = contrastRatio(text, card)
                    assertTrue("hue $hue on $name is only $ratio:1", ratio >= TEXT_CONTRAST)
                }
                val onButton = contrastingInkRatio(color.toArgb())
                assertTrue("the button of hue $hue on $name is only $onButton:1", onButton >= TEXT_CONTRAST)
            }
        }
    }

    private fun ColorScheme.textPairs(): List<Pair<Color, Color>> = listOf(
        onPrimary to primary,
        onPrimaryContainer to primaryContainer,
        onSecondary to secondary,
        onSecondaryContainer to secondaryContainer,
        onTertiary to tertiary,
        onTertiaryContainer to tertiaryContainer,
        onError to error,
        onErrorContainer to errorContainer,
        inverseOnSurface to inverseSurface,
        inversePrimary to inverseSurface,
        onSurface to surfaceContainerHighest,
        onSurfaceVariant to surfaceContainerHighest,
        primary to surface,
        primary to surfaceContainerHigh,
        error to surface,
    )
}
