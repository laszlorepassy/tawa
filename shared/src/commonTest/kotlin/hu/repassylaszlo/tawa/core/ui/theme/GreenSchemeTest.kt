package hu.repassylaszlo.tawa.core.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertTrue
import org.junit.Test

private const val TEXT_CONTRAST = 4.5
private const val HUES = 360
private const val HUE_STEP = 15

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
        val customs = (0 until HUES step HUE_STEP).flatMap { hue ->
            listOf(0f, 1f).flatMap { saturation ->
                listOf(0f, 1f).map { practiceBandColor(hue.toFloat(), saturation, it) }
            }
        }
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
