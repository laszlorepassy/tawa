package hu.repassylaszlo.tawa.desktop

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isNotEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.runDesktopComposeUiTest
import hu.repassylaszlo.tawa.core.ui.MainScreen
import hu.repassylaszlo.tawa.core.ui.platform.BackHandlers
import hu.repassylaszlo.tawa.core.ui.text.Str
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalTime
import org.junit.Rule
import org.junit.rules.TemporaryFolder

private const val NARROW = 320
private const val USUAL = 460
private const val WIDE = 1200
private const val MANTRA = "Avalokitésvara mantra"

/** Where the arrows of the days and the cards of a mantra are, in a narrow, a usual and a wide window. */
@OptIn(ExperimentalTestApi::class)
class PlacesTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun DesktopComposeUiTest.bounds(text: String): Rect =
        onNodeWithText(text, substring = true).fetchSemanticsNode().boundsInRoot

    private fun DesktopComposeUiTest.arrow(label: Str): Rect =
        onNodeWithContentDescription(texts.get(label)).fetchSemanticsNode().boundsInRoot

    private fun inWindow(width: Int, dark: Boolean = false, test: DesktopComposeUiTest.(TestApp) -> Unit) =
        runDesktopComposeUiTest(width = width, height = 780) {
            show(TestApp(folder.newFolder(), now = LocalTime(20, 0))) { app ->
                runBlocking { app.addPractice(MANTRA, LocalTime(20, 30), type = "COUNT") }
                val state = DesktopState(app.reminders, app.scope, inTray = false)
                setContent { Themed(dark) { WindowContent(app.graph, app.parts, state, BackHandlers(), app.viewModels) } }
                finishOnboarding()
                test(app)
            }
        }

    private fun arrowsStay(width: Int) = inWindow(width) {
        open(MainScreen.REMINDERS)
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

    private fun cardsInOrder(width: Int) = inWindow(width) {
        openPractice(MANTRA)
        awaitPart(texts.get(Str.mantra_today, "0 málá"))
        picture("page-mantra-$width")
        val add = bounds(texts.get(Str.mantras_add_one))
        val type = onNodeWithContentDescription(texts.get(Str.mantras_change)).fetchSemanticsNode()
            .boundsInRoot
        val counter = bounds(texts.get(Str.mantras_counter))
        assertTrue(type.left > add.right && type.right <= width)
        assertEquals(add.center.y, type.center.y)
        // The way to the counter is at the foot, under what is kept of the malas.
        assertTrue(counter.top > bounds(texts.get(Str.mantra_total, "0 málá", "0")).bottom)
        click(texts.get(Str.mantras_counter))
        waitUntil(timeoutMillis = SCREEN_WAIT) { isGone(texts.get(Str.mantras_counter)) }
        // The help is open the first time, and after that only when it is asked for.
        val hint = texts.get(Str.mantras_counter_hint_tap)
        await(hint)
        picture("counter-help-$width")
        click(texts.get(Str.action_dismiss))
        waitUntil(timeoutMillis = SCREEN_WAIT) { isGone(hint) }
        picture("counter-$width")
        val help = onNodeWithContentDescription(texts.get(Str.mantras_counter_help))
        help.performClick()
        await(hint)
        help.performClick()
        waitUntil(timeoutMillis = SCREEN_WAIT) { isGone(hint) }
    }

    @Test
    fun `the cards of a mantra are in their order in a narrow window`() = cardsInOrder(NARROW)

    @Test
    fun `the cards of a mantra are in their order in a window of the usual size`() = cardsInOrder(USUAL)

    @Test
    fun `the cards of a mantra are in their order in a wide window`() = cardsInOrder(WIDE)

    @Test
    fun `the malas of today are added, typed and lowered`() = inWindow(USUAL, dark = true) { app ->
        val id = runBlocking { app.graph.database.practiceDao().findAllSnapshot() }.single().id
        fun malas() = runBlocking { app.entries(id) }.sumOf { it.value ?: 0 }
        openPractice(MANTRA)
        click(texts.get(Str.mantras_add_one))
        awaitPart(texts.get(Str.mantra_today, "1 málá"))
        open(MainScreen.PRACTICES)
        picture("practices-dark")
        openPractice(MANTRA)
        click(texts.get(Str.mantras_add_one))
        awaitPart(texts.get(Str.mantra_today, "2 málá"))
        picture("page-mantra-dark")
        for (number in listOf(12, 5, 0)) {
            onNodeWithContentDescription(texts.get(Str.mantras_change)).performClick()
            onNode(hasSetTextAction()).performTextReplacement("$number")
            if (number == 5) picture("type-malas-dark")
            click(texts.get(Str.mala_count_save))
            val none = texts.get(Str.mantra_today, "0 málá")
            awaitPart(if (number == 0) none else texts.get(Str.mantra_today, "$number málá"))
            waitUntil(timeoutMillis = SCREEN_WAIT) { malas() == number }
        }
        click(texts.get(Str.mantras_counter))
        picture("counter-dark")
    }

    @Test
    fun `a tap on the bar of paused reminders resumes them`() = inWindow(NARROW) { app ->
        open(MainScreen.REMINDERS)
        assertTrue(isGone(texts.get(Str.today_paused)))
        app.parts.settings.setPaused(true)
        await(texts.get(Str.today_paused))
        picture("paused-$NARROW")
        click(texts.get(Str.today_paused))
        waitUntil(timeoutMillis = SCREEN_WAIT) { !app.parts.settings.choices.value.paused }
        waitUntil(timeoutMillis = SCREEN_WAIT) { isGone(texts.get(Str.today_paused)) }
    }
}
