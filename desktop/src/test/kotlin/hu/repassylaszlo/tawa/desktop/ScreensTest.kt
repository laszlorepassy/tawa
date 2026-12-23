package hu.repassylaszlo.tawa.desktop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import hu.repassylaszlo.tawa.core.ui.AppLanguage
import hu.repassylaszlo.tawa.core.ui.MainScreen
import hu.repassylaszlo.tawa.core.ui.platform.BackHandlers
import hu.repassylaszlo.tawa.core.ui.text.LocalTexts
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.theme.TawaTheme
import hu.repassylaszlo.tawa.domain.model.PracticeType
import java.io.File
import java.time.LocalTime
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.rules.TemporaryFolder

private const val WAIT_MILLIS = 10_000L

/** Goes through the app as its user would, and leaves pictures of the screens in `out/desktopScreens`. */
@OptIn(ExperimentalTestApi::class)
class ScreensTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val texts = WindowsTexts.HUNGARIAN

    @Test
    fun `from the first start to an answered reminder`() = runDesktopComposeUiTest(width = 460, height = 780) {
        TestApp(folder.root, now = LocalTime.of(20, 0)).use { app ->
            app.graph.settings.setLanguage(AppLanguage.HUNGARIAN)
            val state = DesktopState(app.graph, app.scope, inTray = false)
            setContent { Themed { WindowContent(app.graph, state, BackHandlers()) } }

            click(texts.get(Str.preset_tawa))
            click(texts.get(Str.preset_avalokiteshvara))
            click(texts.get(Str.onboarding_action_finish))
            await(texts.get(Str.today_section_later))
            picture("reminders")
            for (screen in MainScreen.entries.drop(1)) {
                onNodeWithContentDescription(texts.get(Str.menu_open)).performClick()
                waitForIdle()
                if (screen == MainScreen.TIMER) picture("menu")
                // The title of a screen can be the same text.
                onAllNodes(hasText(texts.get(screen.label))).onLast().performClick()
                waitForIdle()
                picture(screen.name.lowercase())
            }
            onNodeWithText(texts.own.pause).performScrollTo().performClick()
            waitUntil(timeoutMillis = WAIT_MILLIS) { app.graph.settings.choices.value.paused }

            runBlocking {
                app.tick()
                app.tick(LocalTime.of(20, 30))
            }
            assertEquals(listOf(texts.get(Str.preset_avalokiteshvara)), app.shown)
            state.actions.onYes(app.graph.notices.shown.value.single())
            onNode(hasSetTextAction()).performTextInput("3")
            picture("mala-question")
            click(texts.get(Str.mala_count_save))
            waitUntil(timeoutMillis = WAIT_MILLIS) { app.shown.isEmpty() }
            val practices = runBlocking { app.graph.database.practiceDao().findAllSnapshot() }
            val mantra = practices.single { it.practiceType == "COUNT" }
            assertEquals(3, runBlocking { app.entries(mantra.id) }.single().value)
        }
    }

    @Test
    fun `a yes to a sitting opens the running timer`() = runDesktopComposeUiTest(width = 460, height = 780) {
        TestApp(folder.root, now = LocalTime.of(20, 0)).use { app ->
            val id = runBlocking { app.addPractice("Shiné", LocalTime.of(20, 10)) }
            runBlocking {
                app.tick()
                app.tick(LocalTime.of(20, 10))
            }
            val state = DesktopState(app.graph, app.scope, inTray = false)
            setContent { Themed { WindowContent(app.graph, state, BackHandlers()) } }
            click(texts.get(Str.onboarding_action_finish))
            state.actions.onYes(app.graph.notices.shown.value.single())
            await(texts.get(Str.timer_stop))
            picture("sitting")
            assertEquals("COMPLETED", runBlocking { app.entries(id) }.single().status)
            assertEquals(emptyList(), app.shown)
        }
    }

    @Test
    fun `the pop-up has the three answers`() = runDesktopComposeUiTest(width = 380, height = 248) {
        val answers = mutableListOf<String>()
        val actions = ReminderActions({ answers += "yes" }, { answers += "no" }, { answers += "later" })
        val notices = listOf("TAWA", "Avalokitésvara mantra, egy igazán hosszú névvel, amely nem fér ki")
            .mapIndexed { index, name -> Notice(index.toLong(), name, PracticeType.TIMED) }
        setContent { Themed(dark = true) { PopupContent(notices, actions) } }
        picture("popup")
        val labels = listOf(Str.notification_action_yes, Str.notification_action_no).map { texts.get(it) }
        for (label in labels + texts.own.close) {
            onAllNodes(hasText(label)).onFirst().performClick()
        }
        assertEquals(listOf("yes", "no", "later"), answers)
    }

    @Composable
    private fun Themed(dark: Boolean = false, content: @Composable () -> Unit) =
        CompositionLocalProvider(LocalTexts provides texts) { TawaTheme(dark, content) }

    private fun DesktopComposeUiTest.await(text: String) = waitUntil(timeoutMillis = WAIT_MILLIS) {
        onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
    }

    private fun DesktopComposeUiTest.click(text: String) {
        await(text)
        onNodeWithText(text).performClick()
        waitForIdle()
    }

    private fun DesktopComposeUiTest.picture(name: String) {
        waitForIdle()
        val file = File(System.getProperty("tawa.screens"), "$name.png")
        file.parentFile.mkdirs()
        // A dialog is a root of its own, over the screen.
        ImageIO.write(onAllNodes(isRoot()).onLast().captureToImage().toAwtImage(), "png", file)
    }
}
