package hu.repassylaszlo.tawa.desktop

import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.runDesktopComposeUiTest
import hu.repassylaszlo.tawa.core.ui.MainScreen
import hu.repassylaszlo.tawa.core.ui.platform.BackHandlers
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.farewell.Farewell
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalTime
import org.junit.Rule
import org.junit.rules.TemporaryFolder

/** The page of the last native version, which is shown in place of the app. */
@OptIn(ExperimentalTestApi::class)
class FarewellTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `the farewell is shown when one is passed, and Later hides it`() =
        runDesktopComposeUiTest(width = 460, height = 780) {
            show(TestApp(folder.root, now = LocalTime(20, 0))) { app ->
                runBlocking { app.addPractice("Meditáció") }
                val state = DesktopState(app.reminders, app.scope, inTray = false)
                val farewell = Farewell(Str.farewell_warning_desktop, uninstall = null)
                setContent {
                    Themed { WindowContent(app.graph, app.parts, state, BackHandlers(), app.viewModels, farewell) }
                }
                await(texts.get(Str.farewell_title))
                assertTrue(isGone("Meditáció"))
                scrollAndClick(texts.get(Str.farewell_later))
                await("Meditáció")
                awaitScreen(MainScreen.PRACTICES)
                assertTrue(isGone(texts.get(Str.farewell_title)))
            }
        }

    @Test
    fun `the uninstall button is enabled, and asks first when nothing was saved on the page`() =
        runDesktopComposeUiTest(width = 460, height = 780) {
            show(TestApp(folder.root, now = LocalTime(20, 0))) { app ->
                runBlocking { app.addPractice("Meditáció") }
                val state = DesktopState(app.reminders, app.scope, inTray = false)
                var uninstalled = false
                val farewell = Farewell(Str.farewell_warning_android, uninstall = { uninstalled = true })
                setContent {
                    Themed { WindowContent(app.graph, app.parts, state, BackHandlers(), app.viewModels, farewell) }
                }
                await(texts.get(Str.farewell_title))
                // Nothing was exported: the page has no result of an export, and the button is there anyway.
                assertTrue(isGone(texts.get(Str.portability_export_success)))
                onNodeWithText(texts.get(Str.farewell_uninstall)).assertIsEnabled()
                scrollAndClick(texts.get(Str.farewell_uninstall))
                await(texts.get(Str.farewell_save_first))
                assertFalse(uninstalled)
                click(texts.get(Str.farewell_anyway))
                assertTrue(uninstalled)
            }
        }

    @Test
    fun `the save first button of the question is there, and the removal waits for it`() =
        runDesktopComposeUiTest(width = 460, height = 780) {
            show(TestApp(folder.root, now = LocalTime(20, 0))) { app ->
                runBlocking { app.addPractice("Meditáció") }
                val state = DesktopState(app.reminders, app.scope, inTray = false)
                var uninstalled = false
                val farewell = Farewell(
                    Str.farewell_warning_desktop,
                    uninstall = { uninstalled = true },
                    confirms = true,
                )
                setContent {
                    Themed { WindowContent(app.graph, app.parts, state, BackHandlers(), app.viewModels, farewell) }
                }
                await(texts.get(Str.farewell_title))
                scrollAndClick(texts.get(Str.farewell_uninstall))
                await(texts.get(Str.farewell_save_first))
                // Its export opens the place where the file is saved, which the test does not open.
                assertFalse(uninstalled)
            }
        }

    @Test
    fun `nothing is shown instead of the app by default`() =
        runDesktopComposeUiTest(width = 460, height = 780) {
            show(TestApp(folder.root, now = LocalTime(20, 0))) { app ->
                runBlocking { app.addPractice("Meditáció") }
                val state = DesktopState(app.reminders, app.scope, inTray = false)
                setContent { Themed { WindowContent(app.graph, app.parts, state, BackHandlers(), app.viewModels) } }
                await("Meditáció")
                awaitScreen(MainScreen.PRACTICES)
                assertTrue(isGone(texts.get(Str.farewell_title)))
            }
        }

    /** The buttons at the foot of the page are under the window's edge, where a click would not reach them. */
    private fun DesktopComposeUiTest.scrollAndClick(text: String) {
        await(text)
        onNodeWithText(text).performScrollTo().performClick()
        waitForIdle()
    }
}
