package hu.repassylaszlo.tawa.desktop

import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import hu.repassylaszlo.tawa.core.ui.platform.BackHandlers
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.reminding.SittingSetup
import hu.repassylaszlo.tawa.reminding.setupKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalTime
import org.junit.Rule
import org.junit.rules.TemporaryFolder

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

    private fun TestApp.setups() = runBlocking { graph.sittingSettings.setups.first() }

    @Test
    fun `the bell is for all the gongs, and off only when none is heard`() =
        runDesktopComposeUiTest(width = 460, height = 780) {
            show(TestApp(folder.root, now = LocalTime(20, 0))) { app ->
                val id = runBlocking { app.addPractice("Shiné") }
                val state = DesktopState(app.reminders, app.scope, inTray = false)
                setContent { Themed { WindowContent(app.graph, app.parts, state, BackHandlers(), app.viewModels) } }
                finishOnboarding()
                openPractice("Shiné")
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
                val key = checkNotNull(runBlocking { app.graph.repository.findById(id) }).setupKey
                assertEquals(SittingSetup(isHeardOnPc = false), app.setups().of(key))
                assertEquals(SittingSetup(), app.setups().general)
            }
        }

    @Test
    fun `each practice brings back what was set for it, and its reminders use it`() =
        runDesktopComposeUiTest(width = 460, height = 780) {
            show(TestApp(folder.root, now = LocalTime(20, 0))) { app ->
                val id = runBlocking { app.addPractice("Tonglen", LocalTime(20, 10)) }
                app.time.time = LocalTime(20, 1)
                runBlocking { app.addPractice("Shiné") }
                val state = DesktopState(app.reminders, app.scope, inTray = false)
                setContent { Themed { WindowContent(app.graph, app.parts, state, BackHandlers(), app.viewModels) } }
                finishOnboarding()
                openPractice("Tonglen")
                click("5:00")
                click("20")
                await("20:00")
                tapIcon(Str.timer_quick_texts, texts.get(Str.settings_off))
                flip(0)
                picture("timer-quick-texts")
                val shown = "${texts.get(Str.timer_quick_texts)}: ${texts.get(Str.settings_opening)}"
                val none = "${texts.get(Str.timer_quick_texts)}: ${texts.get(Str.settings_off)}"
                awaitDescription(shown)
                closeSheet()

                openPractice("Shiné")
                await("5:00")
                awaitDescription(none)
                openPractice("Tonglen")
                await("20:00")
                awaitDescription(shown)

                runBlocking {
                    app.tick()
                    app.tick(LocalTime(20, 10))
                }
                state.actions.onYes(app.reminders.notices.shown.value.single())
                await(texts.get(Str.sitting_opening_default))
                val sitting = checkNotNull(app.graph.sittingStore.running.value)
                assertEquals(20 to true, sitting.minutes to sitting.setup?.opening)
                assertEquals(id, sitting.slot?.practiceId)
            }
        }
}
