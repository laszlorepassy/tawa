package hu.repassylaszlo.tawa.desktop

import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.runDesktopComposeUiTest
import hu.repassylaszlo.tawa.core.ui.MainScreen
import hu.repassylaszlo.tawa.core.ui.platform.BackHandlers
import hu.repassylaszlo.tawa.core.ui.text.Str
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.rules.TemporaryFolder

/** What is shown when the app is opened, and while it is empty. */
@OptIn(ExperimentalTestApi::class)
class OpeningTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `the menu is open whenever the user opens the app, but not for a reminder`() =
        runDesktopComposeUiTest(width = 460, height = 780) {
            show(TestApp(folder.root, now = LocalTime.of(20, 0))) { app ->
                runBlocking { app.addPractice("Mani", LocalTime.of(20, 10), type = "COUNT") }
                var state by mutableStateOf(DesktopState(app.graph, app.scope, inTray = false))
                setContent { key(state) { Themed { WindowContent(app.graph, state, BackHandlers()) } } }
                click(texts.get(Str.onboarding_action_finish))
                awaitMenu()
                picture("menu-at-start")
                chooseFromMenu(MainScreen.TIMER)
                assertTrue(!isMenuOpen())
                waitUntil(timeoutMillis = SCREEN_WAIT) {
                    runBlocking { app.graph.reminderSettings.lastScreen.first() } == MainScreen.TIMER
                }

                // The window comes back from the tray where it was left, with the menu.
                state.closeWindow()
                state.openWindow()
                awaitMenu(MainScreen.TIMER)
                chooseFromMenu(MainScreen.TIMER)
                // It is open already, and only comes to the front.
                state.openWindow()
                waitForIdle()
                assertTrue(!isMenuOpen())

                // The menu was left open, and is not in the way of what a reminder asks.
                state.closeWindow()
                state.openWindow()
                awaitMenu(MainScreen.TIMER)
                state.closeWindow()
                runBlocking {
                    app.tick()
                    app.tick(LocalTime.of(20, 10))
                }
                state.actions.onYes(app.graph.notices.shown.value.single())
                await(texts.get(Str.mala_count_save))
                assertTrue(!isMenuOpen())
                click(texts.get(Str.action_cancel))

                // The next start: the last screen, with the menu.
                state = DesktopState(app.graph, app.scope, inTray = false)
                awaitMenu(MainScreen.TIMER)
                chooseFromMenu(MainScreen.TIMER)
                click(texts.get(Str.timer_start))
                await(texts.get(Str.timer_stop))
                // Someone may be sitting in front of it.
                state.closeWindow()
                state.openWindow()
                waitForIdle()
                assertTrue(!isMenuOpen())
            }
        }

    @Test
    fun `an empty Today says where a practice can be added`() = runDesktopComposeUiTest(width = 460, height = 780) {
        show(TestApp(folder.root, now = LocalTime.of(20, 0))) { app ->
            var state by mutableStateOf(DesktopState(app.graph, app.scope, inTray = false))
            setContent { key(state) { Themed { WindowContent(app.graph, state, BackHandlers()) } } }
            finishOnboarding()
            runBlocking { app.graph.database.practiceDao().deleteAll() }
            // The presets are offered while there is no practice.
            await(texts.get(Str.presets_add))
            onNodeWithText(texts.get(Str.today_add_hint)).performScrollTo().assertIsDisplayed()
            picture("reminders-presets")
            runBlocking { app.graph.reminderSettings.setOnboardingDone(presetsSkipped = true) }
            await(texts.get(Str.today_empty))
            onNodeWithText(texts.get(Str.today_add_hint)).assertIsDisplayed()
            picture("reminders-empty")
            onNodeWithContentDescription(texts.get(Str.practice_list_more_options)).performClick()
            click(texts.get(Str.today_add_practice))
            await(texts.get(Str.practice_editor_name_label))
        }
    }
}
