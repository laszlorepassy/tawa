package hu.repassylaszlo.tawa.desktop

import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import hu.repassylaszlo.tawa.core.ui.MainScreen
import hu.repassylaszlo.tawa.core.ui.platform.BackHandlers
import hu.repassylaszlo.tawa.core.ui.text.Str
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalTime
import org.junit.Rule
import org.junit.rules.TemporaryFolder

/** What is shown when the app is opened, and while it is empty. */
@OptIn(ExperimentalTestApi::class)
class OpeningTest {
    @get:Rule
    val folder = TemporaryFolder()

    private suspend fun TestApp.addMeditation() = addPractice("Meditáció")

    @Test
    fun `the app opens on the practices, and a sitting covers whatever it was started on`() =
        runDesktopComposeUiTest(width = 460, height = 780) {
            show(TestApp(folder.root, now = LocalTime(20, 0))) { app ->
                runBlocking { app.addMeditation() }
                val state = DesktopState(app.reminders, app.scope, inTray = false)
                setContent { Themed { WindowContent(app.graph, app.parts, state, BackHandlers(), app.viewModels) } }
                finishOnboarding()
                fun sit(start: () -> Unit) {
                    start()
                    await(texts.get(Str.timer_stop))
                    assertTrue(!hasNavigation())
                    click(texts.get(Str.timer_stop))
                    waitUntil(timeoutMillis = SCREEN_WAIT) { app.graph.sittingStore.running.value == null }
                    awaitScreen(MainScreen.PRACTICES)
                }
                openPractice("Meditáció")
                sit { click(texts.get(Str.timer_begin)) }
                await(texts.get(Str.timer_begin))
                onNodeWithContentDescription(texts.get(Str.action_back)).performClick()
                await(texts.get(Str.free_timer_supporting))
                awaitScreen(MainScreen.PRACTICES)
            }
        }

    @Test
    fun `a screen under More leads back to it, and the next start is on the practices`() =
        runDesktopComposeUiTest(width = 460, height = 780) {
            show(TestApp(folder.root, now = LocalTime(20, 0))) { app ->
                var state by mutableStateOf(DesktopState(app.reminders, app.scope, inTray = false))
                val handlers = BackHandlers()
                setContent { key(state) { Themed { WindowContent(app.graph, app.parts, state, handlers, app.viewModels) } } }
                finishOnboarding()
                openMore()
                picture("more")
                open(MainScreen.BACKUP)
                awaitScreen(MainScreen.BACKUP)
                onNodeWithContentDescription(texts.get(Str.action_back)).performClick()
                await(texts.get(Str.menu_about))
                open(MainScreen.SETTINGS)
                await(texts.get(Str.settings_language))
                assertTrue(runOnIdle { handlers.back() })
                await(texts.get(Str.menu_about))
                onNodeWithContentDescription(texts.get(Str.action_back)).assertDoesNotExist()

                runBlocking { app.addMeditation() }
                state = DesktopState(app.reminders, app.scope, inTray = false)
                finishOnboarding()
                await("Meditáció")
            }
        }

    @Test
    fun `a wide window has the navigation at its side`() = runDesktopComposeUiTest(width = 1000, height = 700) {
        show(TestApp(folder.root, now = LocalTime(20, 0))) { app ->
            val names = mapOf("Meditáció" to "TIMED", "Mantra" to "COUNT", "Jóga" to "UNTIMED")
            names.entries.forEachIndexed { minute, (name, type) ->
                app.time.time = LocalTime(20, minute)
                runBlocking { app.addPractice(name, LocalTime(21, minute), type = type) }
            }
            val state = DesktopState(app.reminders, app.scope, inTray = false)
            setContent { Themed { WindowContent(app.graph, app.parts, state, BackHandlers(), app.viewModels) } }
            finishOnboarding()
            val more = onNodeWithText(texts.get(Str.menu_more)).getBoundsInRoot()
            assertTrue(more.right < 200.dp && more.bottom < 500.dp)
            picture("practices-wide")
            open(MainScreen.REMINDERS)
            picture("reminders-wide")
            for (name in names.keys) {
                openPractice(name)
                picture("page-wide-${names[name]?.lowercase()}")
            }
        }
    }

    @Test
    fun `an app without a practice begins with a new one, and only once`() =
        runDesktopComposeUiTest(width = 460, height = 780) {
            show(TestApp(folder.root, now = LocalTime(20, 0))) { app ->
                val state = DesktopState(app.reminders, app.scope, inTray = false)
                setContent { Themed { WindowContent(app.graph, app.parts, state, BackHandlers(), app.viewModels) } }
                await(texts.get(Str.practice_editor_name_label))
                picture("first-practice")
                finishOnboarding()
                await(texts.get(Str.practice_list_empty_active))
                picture("practices-empty")
                open(MainScreen.REMINDERS)
                await(texts.get(Str.today_empty))
                picture("reminders-empty")
                open(MainScreen.PRACTICES)
                await(texts.get(Str.practice_list_empty_active))
                click("+ ${texts.get(Str.practice_list_add_practice)}")
                onNode(hasSetTextAction() and hasText(texts.get(Str.practice_editor_name_label)))
                    .performTextInput("Csend")
                click(texts.get(Str.practice_editor_save))
                awaitScreen(MainScreen.PRACTICES)
                await("Csend")
            }
        }

    @Test
    fun `the first page can be put off, and does not come back at the next start`() =
        runDesktopComposeUiTest(width = 460, height = 780) {
            show(TestApp(folder.root, now = LocalTime(20, 0), relay = "ws://localhost:1")) { app ->
                var state by mutableStateOf(DesktopState(app.reminders, app.scope, inTray = false))
                setContent { key(state) { Themed { WindowContent(app.graph, app.parts, state, BackHandlers(), app.viewModels) } } }
                await(texts.get(Str.start_title))
                picture("start")
                click(texts.get(Str.start_later))
                awaitScreen(MainScreen.PRACTICES)
                await(texts.get(Str.practice_list_empty_active))
                await(texts.get(Str.free_timer_supporting))
                runBlocking { app.graph.reminderSettings.startPutOff.first { it } }

                state = DesktopState(app.reminders, app.scope, inTray = false)
                await(texts.get(Str.practice_list_empty_active))
                waitForIdle()
                assertTrue(isGone(texts.get(Str.start_title)))
            }
        }

    @Test
    fun `the first page leads to the restore of a backup`() =
        runDesktopComposeUiTest(width = 460, height = 780) {
            show(TestApp(folder.root, now = LocalTime(20, 0), relay = "ws://localhost:1")) { app ->
                val state = DesktopState(app.reminders, app.scope, inTray = false)
                setContent { Themed { WindowContent(app.graph, app.parts, state, BackHandlers(), app.viewModels) } }
                await(texts.get(Str.start_title))
                click(texts.get(Str.start_restore))
                awaitScreen(MainScreen.BACKUP)
            }
        }
}
