package hu.repassylaszlo.tawa.desktop

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.runDesktopComposeUiTest
import hu.repassylaszlo.tawa.core.ui.MainScreen
import hu.repassylaszlo.tawa.core.ui.platform.BackHandlers
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.reminding.IntervalGong
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.time.LocalTime
import kotlin.test.Test

/** The timer as it was set, kept under a name. */
@OptIn(ExperimentalTestApi::class)
class SittingSetTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `the timer is saved under a name, and set again with one tap`() =
        runDesktopComposeUiTest(width = 460, height = 780) {
            show(TestApp(folder.root, now = LocalTime.of(20, 0))) { app ->
                runBlocking { listOf("Shiné", "Tonglen").forEach { app.addPractice(it) } }
                val state = DesktopState(app.graph, app.scope, inTray = false)
                setContent { Themed { WindowContent(app.graph, state, BackHandlers()) } }
                finishOnboarding()
                await("Tonglen")
                open(MainScreen.TIMER)
                val open = texts.get(Str.timer_practice_of, texts.get(Str.timer_open_practice))
                val tonglen = texts.get(Str.timer_practice_of, "Tonglen")
                click(open)
                click("Tonglen")

                // The strip is there before anything is saved.
                onNodeWithContentDescription(texts.get(Str.sitting_set_delete)).assertDoesNotExist()
                picture("timer-set-none")
                onNodeWithContentDescription(texts.get(Str.sitting_set_save)).performClick()
                await(texts.get(Str.sitting_set_supporting))
                onNode(hasSetTextAction()).performTextReplacement("Este")
                picture("timer-set-save")
                click(texts.get(Str.mala_count_save))
                await("Este")
                runBlocking { app.graph.sittingSettings.setIntervalGong(IntervalGong.HALFWAY) }
                click(tonglen)
                click(texts.get(Str.timer_open_practice))
                await(open)
                click("Este")
                await(tonglen)
                waitUntil(timeoutMillis = SCREEN_WAIT) {
                    runBlocking { app.graph.sittingSettings.intervalGong.first() } == IntervalGong.OFF
                }
                picture("timer-set")
                // The one in use is the one to delete.
                onNodeWithContentDescription(texts.get(Str.sitting_set_delete)).performClick()
                await(texts.get(Str.practice_delete_dialog_title, "Este"))
                picture("timer-set-delete")
                click(texts.get(Str.practice_list_delete))
                waitUntil(timeoutMillis = SCREEN_WAIT) { isGone("Este") }
            }
        }
}
