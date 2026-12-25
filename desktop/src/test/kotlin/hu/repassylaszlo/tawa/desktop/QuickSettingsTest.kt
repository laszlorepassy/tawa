package hu.repassylaszlo.tawa.desktop

import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import hu.repassylaszlo.tawa.core.ui.MainScreen
import hu.repassylaszlo.tawa.core.ui.platform.BackHandlers
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.reminding.OPEN_SETUP_KEY
import hu.repassylaszlo.tawa.reminding.SittingSetup
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals

/** The icons under the ring of the timer, and that each practice keeps what was set for it there. */
@OptIn(ExperimentalTestApi::class)
class QuickSettingsTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun DesktopComposeUiTest.awaitDescription(text: String) = waitUntil(timeoutMillis = SCREEN_WAIT) {
        onAllNodes(hasContentDescription(text)).fetchSemanticsNodes().isNotEmpty()
    }

    private fun DesktopComposeUiTest.tapIcon(name: Str, chosen: String) {
        val text = "${texts.get(name)}: $chosen"
        awaitDescription(text)
        onNodeWithContentDescription(text).performClick()
        waitForIdle()
    }

    private fun DesktopComposeUiTest.flip(number: Int) {
        onAllNodes(isToggleable())[number].performClick()
        waitForIdle()
    }

    private fun DesktopComposeUiTest.choosePractice(from: String, to: String) {
        click(texts.get(Str.timer_practice_of, from))
        click(to)
    }

    private fun TestApp.setups() = runBlocking { graph.sittingSettings.setups.first() }

    @Test
    fun `the bell is for all the gongs, and off only when none is heard`() =
        runDesktopComposeUiTest(width = 460, height = 780) {
            show(TestApp(folder.root, now = LocalTime.of(20, 0))) { app ->
                val state = DesktopState(app.graph, app.scope, inTray = false)
                setContent { Themed { WindowContent(app.graph, state, BackHandlers()) } }
                finishOnboarding()
                open(MainScreen.TIMER)
                val interval = texts.get(Str.settings_sitting_interval)
                val halfway = texts.get(Str.settings_sitting_interval_halfway)
                picture("timer-quick")
                tapIcon(Str.sitting_settings_signal, texts.get(Str.settings_on))
                click(interval)
                click(halfway)
                picture("timer-quick-signal")
                val signal = texts.get(Str.sitting_settings_signal)
                awaitDescription("$signal: ${texts.get(Str.settings_on)}, $interval: $halfway")
                flip(0)
                awaitDescription("$signal: $interval: $halfway")
                click(interval)
                click(texts.get(Str.settings_off))
                awaitDescription("$signal: ${texts.get(Str.settings_off)}")
                assertEquals(SittingSetup(isHeardOnPc = false), app.setups().of(OPEN_SETUP_KEY))
                assertEquals(SittingSetup(), app.setups().general)
            }
        }

    @Test
    fun `each practice brings back what was set for it, and its reminders use it`() =
        runDesktopComposeUiTest(width = 460, height = 780) {
            show(TestApp(folder.root, now = LocalTime.of(20, 0))) { app ->
                val id = runBlocking { app.addPractice("Tonglen", LocalTime.of(20, 10)) }
                app.time.time = LocalTime.of(20, 1)
                runBlocking { app.addPractice("Shiné") }
                val state = DesktopState(app.graph, app.scope, inTray = false)
                setContent { Themed { WindowContent(app.graph, state, BackHandlers()) } }
                finishOnboarding()
                open(MainScreen.TIMER)
                val open = texts.get(Str.timer_open_practice)
                choosePractice(open, "Tonglen")
                click("5:00")
                click("20")
                await("20:00")
                tapIcon(Str.timer_quick_texts, texts.get(Str.settings_off))
                flip(0)
                picture("timer-quick-texts")
                val shown = "${texts.get(Str.timer_quick_texts)}: ${texts.get(Str.settings_opening)}"
                val none = "${texts.get(Str.timer_quick_texts)}: ${texts.get(Str.settings_off)}"
                awaitDescription(shown)
                onNodeWithContentDescription(texts.get(Str.action_close)).performClick()
                waitForIdle()

                choosePractice("Tonglen", "Shiné")
                await("5:00")
                awaitDescription(none)
                choosePractice("Shiné", "Tonglen")
                await("20:00")
                awaitDescription(shown)

                runBlocking {
                    app.tick()
                    app.tick(LocalTime.of(20, 10))
                }
                state.actions.onYes(app.graph.notices.shown.value.single())
                await(texts.get(Str.sitting_opening_default))
                val sitting = checkNotNull(app.graph.sittingStore.running.value)
                assertEquals(20 to true, sitting.minutes to sitting.setup?.opening)
                assertEquals(id, sitting.slot?.practiceId)
            }
        }
}
