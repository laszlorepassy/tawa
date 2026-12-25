package hu.repassylaszlo.tawa.desktop

import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import hu.repassylaszlo.tawa.core.ui.MainScreen
import hu.repassylaszlo.tawa.core.ui.platform.BackHandlers
import hu.repassylaszlo.tawa.core.ui.text.Str
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertTrue

/** What is shown when the app is opened, and while it is empty. */
@OptIn(ExperimentalTestApi::class)
class OpeningTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `the app opens where it was left, and its navigation is hidden during a sitting`() =
        runDesktopComposeUiTest(width = 460, height = 780) {
            show(TestApp(folder.root, now = LocalTime.of(20, 0))) { app ->
                var state by mutableStateOf(DesktopState(app.graph, app.scope, inTray = false))
                setContent { key(state) { Themed { WindowContent(app.graph, state, BackHandlers()) } } }
                finishOnboarding()
                open(MainScreen.TIMER)
                waitUntil(timeoutMillis = SCREEN_WAIT) {
                    runBlocking { app.graph.reminderSettings.lastScreen.first() } == MainScreen.TIMER
                }
                state.closeWindow()
                state.openWindow()
                awaitScreen(MainScreen.TIMER)

                // The next start.
                state = DesktopState(app.graph, app.scope, inTray = false)
                awaitScreen(MainScreen.TIMER)
                click(texts.get(Str.timer_start))
                await(texts.get(Str.timer_stop))
                assertTrue(!hasNavigation())
                click(texts.get(Str.timer_stop))
                waitUntil(timeoutMillis = SCREEN_WAIT) { app.graph.sittingStore.running.value == null }
            }
        }

    @Test
    fun `a screen under More leads back to it, also after a start on it`() =
        runDesktopComposeUiTest(width = 460, height = 780) {
            show(TestApp(folder.root, now = LocalTime.of(20, 0))) { app ->
                var state by mutableStateOf(DesktopState(app.graph, app.scope, inTray = false))
                val handlers = BackHandlers()
                setContent { key(state) { Themed { WindowContent(app.graph, state, handlers) } } }
                finishOnboarding()
                openMore()
                picture("more")
                open(MainScreen.STATISTICS)
                awaitScreen(MainScreen.STATISTICS)
                onNodeWithContentDescription(texts.get(Str.action_back)).performClick()
                await(texts.get(Str.menu_about))
                open(MainScreen.SETTINGS)
                waitUntil(timeoutMillis = SCREEN_WAIT) {
                    runBlocking { app.graph.reminderSettings.lastScreen.first() } == MainScreen.SETTINGS
                }

                state = DesktopState(app.graph, app.scope, inTray = false)
                await(texts.get(Str.settings_language))
                awaitScreen(MainScreen.SETTINGS)
                assertTrue(runOnIdle { handlers.back() })
                await(texts.get(Str.menu_about))
                onNodeWithContentDescription(texts.get(Str.action_back)).assertDoesNotExist()
            }
        }

    @Test
    fun `a wide window has the navigation at its side`() = runDesktopComposeUiTest(width = 1000, height = 700) {
        show(TestApp(folder.root, now = LocalTime.of(20, 0))) { app ->
            val state = DesktopState(app.graph, app.scope, inTray = false)
            setContent { Themed { WindowContent(app.graph, state, BackHandlers()) } }
            finishOnboarding()
            val more = onNodeWithText(texts.get(Str.menu_more)).getBoundsInRoot()
            assertTrue(more.right < 200.dp && more.bottom < 500.dp)
            picture("reminders-wide")
            open(MainScreen.MANTRAS)
            picture("mantras-wide")
        }
    }

    @Test
    fun `an empty Today says where a practice can be added`() = runDesktopComposeUiTest(width = 460, height = 780) {
        show(TestApp(folder.root, now = LocalTime.of(20, 0))) { app ->
            var state by mutableStateOf(DesktopState(app.graph, app.scope, inTray = false))
            setContent { key(state) { Themed { WindowContent(app.graph, state, BackHandlers()) } } }
            finishOnboarding()
            await(texts.get(Str.today_empty))
            picture("reminders-empty")
            click(texts.get(Str.today_empty_add))
            await(texts.get(Str.practice_editor_name_label))
        }
    }
}
