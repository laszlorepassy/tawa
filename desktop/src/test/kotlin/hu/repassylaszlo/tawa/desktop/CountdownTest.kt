package hu.repassylaszlo.tawa.desktop

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import hu.repassylaszlo.tawa.core.time.elapsedMillis
import hu.repassylaszlo.tawa.core.ui.text.LocalTexts
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.theme.DarkColors
import hu.repassylaszlo.tawa.core.ui.theme.LightColors
import hu.repassylaszlo.tawa.core.ui.theme.TawaTheme
import hu.repassylaszlo.tawa.reminding.Countdown
import hu.repassylaszlo.tawa.reminding.SittingReading
import hu.repassylaszlo.tawa.reminding.SittingText
import hu.repassylaszlo.tawa.reminding.SittingWords
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val MINUTE = 60_000L
private const val NAME = "Reggeli ülés"

/** The ring of the running sitting, as it is painted. */
@OptIn(ExperimentalTestApi::class)
class CountdownTest {
    private val texts = WindowsTexts.HUNGARIAN

    @Test
    fun `the ring follows the end of the sitting and is the same when opened again`() =
        runDesktopComposeUiTest(width = 460, height = 700) {
            var endAt by mutableStateOf(elapsedMillis() + 60 * MINUTE)
            var open by mutableStateOf(true)
            setContent { Shown(dark = false) { if (open) Countdown(endAt, 60, {}, name = NAME) } }
            assertShare(1f, picture("countdown-start"))
            endAt = elapsedMillis() + 40 * MINUTE
            assertShare(2 / 3f, picture("countdown-light"))
            open = false
            waitForIdle()
            endAt = elapsedMillis() + 15 * MINUTE
            open = true
            assertShare(1 / 4f, picture("countdown-reopened"))
            endAt = elapsedMillis() - 1
            assertShare(0f, picture("countdown-over"))
            onNodeWithText(texts.get(Str.timer_done)).assertExists()
            onNodeWithText(texts.get(Str.timer_close)).assertExists()
        }

    @Test
    fun `the dark ring has the colours of the dark theme`() = runDesktopComposeUiTest(width = 460, height = 700) {
        val endAt = elapsedMillis() + 40 * MINUTE
        setContent { Shown(dark = true) { Countdown(endAt, 60, {}, name = NAME) } }
        assertShare(2 / 3f, picture("countdown-dark"), dark = true)
    }

    @Test
    fun `on a low screen the button is beside the ring`() = runDesktopComposeUiTest(width = 640, height = 260) {
        val endAt = elapsedMillis() + 40 * MINUTE
        setContent { Shown(dark = false) { Countdown(endAt, 60, {}, name = NAME) } }
        assertShare(2 / 3f, picture("countdown-landscape"))
        assertInside(width = 640, height = 260)
        val time = onNode(hasText(":", substring = true)).getBoundsInRoot()
        assertTrue(onNodeWithText(texts.get(Str.timer_stop)).getBoundsInRoot().left > time.right)
    }

    @Test
    fun `everything fits a small screen with large text`() = runDesktopComposeUiTest(width = 280, height = 440) {
        val endAt = elapsedMillis() + 60 * MINUTE
        setContent { Shown(dark = false, fontScale = 2f) { Countdown(endAt, 90, {}, name = NAME) } }
        assertShare(2 / 3f, picture("countdown-small"))
        assertInside(width = 280, height = 440)
    }

    @Test
    fun `the longest sitting fits into the ring`() =
        runDesktopComposeUiTest(width = 280, height = 440) {
            val endAt = elapsedMillis() + 180 * MINUTE
            setContent { Shown(dark = false, fontScale = 2f) { Countdown(endAt, 180, {}, name = NAME) } }
            picture("countdown-long")
            assertInsideRing("3:00:00")
            assertInside(width = 280, height = 440)
        }

    @Test
    fun `however long the open text, the time and the button that stops it are in sight`() {
        for ((width, height, fontScale) in listOf(Triple(460, 780, 1f), Triple(280, 440, 2f), Triple(640, 260, 1f))) {
            runDesktopComposeUiTest(width, height) {
                val text = texts.get(Str.sitting_opening_default)
                val words = SittingWords(text, texts.get(Str.sitting_dedication_default))
                var stops = 0
                setContent {
                    Shown(dark = false, fontScale) {
                        val reading = SittingReading(words, SittingText.OPENING)
                        Countdown(elapsedMillis() + 30_000, 5, { stops++ }, name = NAME, reading = reading)
                    }
                }
                picture("opening-$width")
                assertInside(width, height, time = "0:")
                onNodeWithText(text).performScrollTo().assertIsDisplayed()
                val stop = onNodeWithText(texts.get(Str.timer_stop))
                val bounds = stop.getBoundsInRoot()
                assertTrue(bounds.bottom - bounds.top >= 16.dp, "$bounds")
                stop.performClick()
                assertEquals(1, stops)
            }
        }
    }

    /** What the user has opened, in a sitting of five minutes with [left] to go. */
    private fun reading(
        left: () -> Long,
        words: SittingWords =
            SittingWords(texts.get(Str.sitting_opening_default), texts.get(Str.sitting_dedication_default)),
        test: DesktopComposeUiTest.(() -> SittingText?, (SittingText?) -> Unit) -> Unit,
    ) =
        runDesktopComposeUiTest(width = 460, height = 780) {
            var open by mutableStateOf<SittingText?>(null)
            val endAt = elapsedMillis() + left()
            setContent {
                Shown(dark = false) {
                    Countdown(endAt, 5, {}, name = NAME, reading = SittingReading(words, open) { open = it })
                }
            }
            waitForIdle()
            test({ open }, { open = it })
        }

    @Test
    fun `the dedication opens by itself once, in the last minute`() {
        reading({ 3 * MINUTE }) { open, _ -> assertEquals(null, open()) }
        reading({ MINUTE / 2 }) { open, _ ->
            assertEquals(SittingText.DEDICATION, open())
            onNodeWithText(texts.get(Str.sitting_dedication)).performClick()
            waitForIdle()
            assertEquals(null, open())
        }
    }

    @Test
    fun `an open text closes when a finger or the wheel goes on past its end`() =
        reading({ 3 * MINUTE }, SittingWords("Om", List(60) { "Line $it" }.joinToString("\n"))) { open, set ->
            set(SittingText.OPENING)
            waitForIdle()
            val text = onNodeWithText("Om")
            text.performTouchInput { swipe(center, center - Offset(0f, 30f)) }
            waitForIdle()
            assertEquals(SittingText.OPENING, open())
            text.performTouchInput { swipe(center, center - Offset(0f, 240f)) }
            waitForIdle()
            assertEquals(null, open())

            // A long one has to be scrolled to its end first.
            set(SittingText.DEDICATION)
            waitForIdle()
            val long = onNodeWithText("Line 0", substring = true)
            long.performMouseInput {
                moveTo(Offset(center.x, 50f))
                repeat(3) { scroll(1f) }
            }
            waitForIdle()
            assertEquals(SittingText.DEDICATION, open())
            long.performMouseInput { repeat(60) { scroll(1f) } }
            waitForIdle()
            // Neither the fine deltas of a trackpad nor single nudges of a wheel close it.
            long.performMouseInput {
                advanceEventTime(1_000)
                repeat(40) { scroll(0.2f) }
                repeat(8) {
                    advanceEventTime(1_000)
                    scroll(1f)
                }
            }
            waitForIdle()
            assertEquals(SittingText.DEDICATION, open())
            long.performMouseInput {
                advanceEventTime(1_000)
                repeat(5) { scroll(1f) }
            }
            waitForIdle()
            assertEquals(null, open())
        }

    @Test
    fun `the dedication is due in the last minute of a longer sitting`() {
        val both = SittingReading(SittingWords("Om", "For all"))
        assertEquals(listOf(SittingText.OPENING, SittingText.DEDICATION), both.texts.map { it.first })
        assertFalse(both.isDedicationDue(MINUTE + 1, minutes = 5))
        assertTrue(both.isDedicationDue(MINUTE, minutes = 5))
        assertFalse(both.isDedicationDue(MINUTE / 2, minutes = 1))
        assertFalse(SittingReading(SittingWords("Om", null)).isDedicationDue(MINUTE, minutes = 5))
        assertEquals(emptyList(), SittingReading().texts)
    }

    /** Within the line of the ring, which is 176 dp wide on this screen. */
    private fun DesktopComposeUiTest.assertInsideRing(text: String) {
        val bounds = onNodeWithText(text).getBoundsInRoot()
        assertTrue(bounds.right - bounds.left < 160.dp, "$text: $bounds")
    }

    @Composable
    private fun Shown(dark: Boolean, fontScale: Float = 1f, content: @Composable () -> Unit) =
        CompositionLocalProvider(LocalTexts provides texts, LocalDensity provides Density(1f, fontScale)) {
            TawaTheme(dark) { Surface(Modifier.fillMaxSize(), content = content) }
        }

    private fun DesktopComposeUiTest.assertInside(width: Int, height: Int, time: String = ":") {
        for (text in listOf(NAME, time, texts.get(Str.timer_stop))) {
            val bounds = onNode(hasText(text, substring = true)).getBoundsInRoot()
            assertTrue(bounds.left >= 0.dp && bounds.top >= 0.dp, "$text: $bounds")
            assertTrue(bounds.right <= width.dp && bounds.bottom <= height.dp, "$text: $bounds")
        }
    }

    /** The coloured share of the ring, going round it at the middle of its line; the round ends add a little. */
    private fun DesktopComposeUiTest.assertShare(expected: Float, picture: BufferedImage, dark: Boolean = false) {
        val colors = if (dark) DarkColors else LightColors
        val rest = colors.primary.toArgb()
        val track = colors.surfaceVariant.toArgb()
        val text = if (expected > 0f) ":" else texts.get(Str.timer_done)
        val time = onNode(hasText(text, substring = true)).getBoundsInRoot()
        val x = ((time.left + time.right) / 2).value
        val y = ((time.top + time.bottom) / 2).value
        val line = (0..x.toInt()).filter { picture.getRGB(it, y.toInt()) in setOf(rest, track) }
        val radius = x - line.average()
        val around = (0 until 360).map { degree ->
            val angle = Math.toRadians(degree - 90.0)
            picture.getRGB((x + radius * cos(angle)).toInt(), (y + radius * sin(angle)).toInt())
        }
        assertTrue(around.count { it == rest || it == track } > 350, "The ring is not whole")
        val share = around.count { it == rest } / 360f
        assertTrue(abs(share - expected) < 0.03f, "$share of the ring is coloured instead of $expected")
        // It empties towards the top from the left, as a clock runs backwards.
        if (expected in 0.1f..0.9f) assertEquals(listOf(rest, track), listOf(around[20], around[330]))
    }

    private fun DesktopComposeUiTest.picture(name: String): BufferedImage {
        waitForIdle()
        val image = onRoot().captureToImage().toAwtImage()
        val file = File(System.getProperty("tawa.screens"), "$name.png")
        file.parentFile.mkdirs()
        ImageIO.write(image, "png", file)
        return image
    }
}
