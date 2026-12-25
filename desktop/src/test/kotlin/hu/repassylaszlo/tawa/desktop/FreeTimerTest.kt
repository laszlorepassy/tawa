package hu.repassylaszlo.tawa.desktop

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import hu.repassylaszlo.tawa.core.ui.MainScreen
import hu.repassylaszlo.tawa.core.ui.platform.BackHandlers
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.reminding.SittingPlan
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The timer that is no practice: nothing of it is recorded, however it ends. */
@OptIn(ExperimentalTestApi::class)
class FreeTimerTest {
    @get:Rule
    val folder = TemporaryFolder()

    private suspend fun TestApp.assertNothingKept(practice: Long) {
        graph.recorder.settle()
        assertEquals(emptyList(), entries(practice))
        assertTrue(graph.sittingStore.unassigned.value.isEmpty())
        assertNull(graph.sittingStore.interrupted.value)
        assertNull(graph.sittingStore.running.value)
    }

    @Test
    fun `a sitting on it is not recorded, not even to the only practice there is`() = runBlocking {
        TestApp(folder.root, now = LocalTime.NOON).use { app ->
            val practice = app.addPractice("Shiné", LocalTime.of(12, 0))
            val plan = app.graph.slotSittings.planFree("Free")
            val minute = 60_000L
            suspend fun start(satMinutes: Int) = app.graph.timer.start(plan).let {
                it.copy(endAt = it.endAt - satMinutes * minute).also(app.graph.sittingStore::setRunning)
            }

            app.graph.timer.stop(start(satMinutes = 3).endAt)
            app.assertNothingKept(practice)
            assertNull(app.graph.recorder.outcome.value)

            start(satMinutes = 3)
            app.graph.timer.keepForRestart()
            app.assertNothingKept(practice)

            start(satMinutes = 3)
            app.graph.timer.start(SittingPlan(minutes = 5, practiceId = practice)).let { app.graph.timer.stop(it.endAt) }
            app.assertNothingKept(practice)

            start(satMinutes = plan.minutes)
            app.assertNothingKept(practice)
            assertEquals(true, app.graph.recorder.outcome.value?.isFree)
        }
    }

    @Test
    fun `it is under the practices, also without any, and remembers its length`() =
        runDesktopComposeUiTest(width = 460, height = 780) {
            show(TestApp(folder.root, now = LocalTime.of(20, 0))) { app ->
                val state = DesktopState(app.graph, app.scope, inTray = false)
                var dark by mutableStateOf(false)
                setContent { Themed(dark) { WindowContent(app.graph, state, BackHandlers()) } }
                finishOnboarding()
                await("+ ${texts.get(Str.practice_list_add_practice)}")
                picture("free-timer-empty-list")
                runBlocking { app.addPractice("Shiné") }
                await("Shiné")
                waitUntil(timeoutMillis = SCREEN_WAIT) { isGone("+ ${texts.get(Str.practice_list_add_practice)}") }
                picture("free-timer-list")
                dark = true
                picture("free-timer-list-dark")
                dark = false
                onNodeWithContentDescription(texts.get(Str.free_timer_open_a11y)).performClick()
                await(texts.get(Str.timer_begin))
                assertNull(app.graph.sittingStore.running.value)
                openFreeTimer()
                await("5:00")
                click("5:00")
                click("20")
                await("20:00")
                picture("free-timer")
                openPractice("Shiné")
                await("5:00")
                openFreeTimer()
                await("20:00")
                click(texts.get(Str.timer_begin))
                await(texts.get(Str.timer_stop))
                assertEquals(20, app.graph.sittingStore.running.value?.minutes)
                val over = checkNotNull(app.graph.sittingStore.running.value).copy(endAt = 0)
                app.graph.sittingStore.setRunning(over)
                await(texts.get(Str.timer_close))
                picture("free-timer-done")
                assertTrue(isGone(texts.get(Str.sitting_note)))
                click(texts.get(Str.timer_close))
                await("20:00")
            }
        }

    /** From the list; there is nothing on its page to edit. */
    private fun DesktopComposeUiTest.openFreeTimer() {
        open(MainScreen.PRACTICES)
        click(texts.get(Str.timer_open_practice))
        waitUntil(timeoutMillis = SCREEN_WAIT) { isGone(texts.get(Str.free_timer_supporting)) }
        assertTrue(onAllNodes(hasContentDescription(texts.get(Str.practice_edit))).fetchSemanticsNodes().isEmpty())
    }
}
