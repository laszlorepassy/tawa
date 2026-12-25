package hu.repassylaszlo.tawa.desktop

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isNotEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import hu.repassylaszlo.tawa.core.ui.MainScreen
import hu.repassylaszlo.tawa.core.ui.platform.BackHandlers
import hu.repassylaszlo.tawa.core.ui.text.Str
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.time.LocalTime
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val NARROW = 320
private const val USUAL = 460
private const val WIDE = 1200

/** Where the arrows of the days and the buttons of a mantra are, in a narrow, a usual and a wide window. */
@OptIn(ExperimentalTestApi::class)
class PlacesTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun DesktopComposeUiTest.bounds(text: String): Rect =
        onNodeWithText(text, substring = true).fetchSemanticsNode().boundsInRoot

    private fun DesktopComposeUiTest.arrow(label: Str): Rect =
        onNodeWithContentDescription(texts.get(label)).fetchSemanticsNode().boundsInRoot

    private fun inWindow(width: Int, test: DesktopComposeUiTest.(TestApp) -> Unit) =
        runDesktopComposeUiTest(width = width, height = 780) {
            show(TestApp(folder.newFolder(), now = LocalTime.of(20, 0))) { app ->
                runBlocking { app.addPractice("Avalokitésvara mantra", LocalTime.of(20, 30), type = "COUNT") }
                val state = DesktopState(app.graph, app.scope, inTray = false)
                setContent { Themed { WindowContent(app.graph, state, BackHandlers()) } }
                finishOnboarding()
                test(app)
            }
        }

    private fun arrowsStay(width: Int) = inWindow(width) {
        val next = hasContentDescription(texts.get(Str.today_next_day))
        onNode(next and isNotEnabled()).assertExists()
        val today = arrow(Str.today_previous_day) to arrow(Str.today_next_day)
        assertTrue(today.first.left < today.second.left)
        picture("day-today-$width")
        repeat(2) { onNodeWithContentDescription(texts.get(Str.today_previous_day)).performClick() }
        await(texts.get(Str.today_back_to_today))
        onNode(next and isEnabled()).assertExists()
        picture("day-past-$width")
        assertEquals(today, arrow(Str.today_previous_day) to arrow(Str.today_next_day))
        val middle = (today.first.left + today.second.right) / 2
        assertTrue(abs(middle - bounds("21.").center.x) <= 1f)
    }

    @Test
    fun `the arrows of the days stay in a narrow window`() = arrowsStay(NARROW)

    @Test
    fun `the arrows of the days stay in a window of the usual size`() = arrowsStay(USUAL)

    @Test
    fun `the arrows of the days stay in a wide window`() = arrowsStay(WIDE)

    private fun buttonsAlike(width: Int) = inWindow(width) {
        open(MainScreen.MANTRAS)
        onNode(hasText(texts.get(Str.mantras_counter))).assertExists()
        picture("mantras-$width")
        val counter = bounds(texts.get(Str.mantras_counter))
        val add = bounds(texts.get(Str.mantras_add_one))
        assertEquals(counter.size, add.size)
        assertTrue(add.right <= width)
    }

    @Test
    fun `the two buttons of a mantra are alike in a narrow window`() = buttonsAlike(NARROW)

    @Test
    fun `the two buttons of a mantra are alike in a window of the usual size`() = buttonsAlike(USUAL)

    @Test
    fun `the two buttons of a mantra are alike in a wide window`() = buttonsAlike(WIDE)

    @Test
    fun `a tap on the bar of paused reminders resumes them`() = inWindow(NARROW) { app ->
        assertTrue(isGone(texts.get(Str.today_paused)))
        app.graph.settings.setPaused(true)
        await(texts.get(Str.today_paused))
        picture("paused-$NARROW")
        click(texts.get(Str.today_paused))
        waitUntil(timeoutMillis = SCREEN_WAIT) { !app.graph.settings.choices.value.paused }
        waitUntil(timeoutMillis = SCREEN_WAIT) { isGone(texts.get(Str.today_paused)) }
    }
}
