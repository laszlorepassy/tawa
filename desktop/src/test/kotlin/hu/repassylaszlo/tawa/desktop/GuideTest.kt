package hu.repassylaszlo.tawa.desktop

import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import hu.repassylaszlo.tawa.core.data.entity.EntryEntity
import hu.repassylaszlo.tawa.core.ui.MainScreen
import hu.repassylaszlo.tawa.core.ui.platform.BackHandlers
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.domain.minusDays
import hu.repassylaszlo.tawa.tracking.MANTRAS_PER_MALA
import hu.repassylaszlo.tawa.practice.PracticePreset
import java.io.File
import kotlin.test.Test
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalTime
import kotlinx.datetime.atStartOfDayIn
import org.junit.Rule
import org.junit.rules.TemporaryFolder

private const val WIDTH = 800f
private const val HEIGHT = 1560f

/** How many of the reminders of each earlier day, and of today, were answered. */
private val ANSWERED = listOf(4, 6, 3, 8, 5, 7, 2)

/**
 * The pictures of the short film about the app on repassylaszlo.hu: `guide-*.png`, and in `guide.txt` the place of each
 * tap, in thousandths of the width and the height.
 */
@OptIn(ExperimentalTestApi::class)
class GuideTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val places = mutableListOf<String>()

    private fun DesktopComposeUiTest.place(picture: String, node: SemanticsMatcher) {
        waitUntil(timeoutMillis = SCREEN_WAIT) { onAllNodes(node).fetchSemanticsNodes().isNotEmpty() }
        val bounds = onAllNodes(node).onLast().fetchSemanticsNode().boundsInWindow
        val thousandths = listOf(bounds.left / WIDTH, bounds.top / HEIGHT, bounds.right / WIDTH, bounds.bottom / HEIGHT)
        places += "$picture " + thousandths.joinToString(" ") { "${(it * 1000).toInt()}" }
    }

    /** Leaves a picture of the screen, and then taps [node] on it. */
    private fun DesktopComposeUiTest.tap(picture: String, node: SemanticsMatcher) {
        place(picture, node)
        picture("guide-$picture")
        onAllNodes(node).onLast().performClick()
        waitForIdle()
    }

    private fun button(text: Str) = hasText(texts.get(text)) and hasClickAction()

    private fun entry(screen: MainScreen) = hasText(texts.get(screen.label)) and isSelectable()

    private suspend fun TestApp.fill() {
        time.date = TODAY.minusDays(ANSWERED.size.toLong())
        graph.presetCreator.create(PracticePreset.TAWA)
        time.date = TODAY
        val practice = graph.database.practiceDao().findAllSnapshot().single()
        val slots = graph.database.reminderSlotDao().findByPracticeId(practice.id).sortedBy { it.minuteOfDay }
        ANSWERED.forEachIndexed { i, count ->
            val day = TODAY.minusDays(ANSWERED.lastIndex - i.toLong())
            slots.take(count).forEach {
                val at = day.atStartOfDayIn(time.zone()) + it.minuteOfDay.minutes
                graph.database.entryDao().insert(
                    EntryEntity(
                        practiceId = practice.id, date = "$day", slotId = it.id, status = "COMPLETED", value = null,
                        answeredAt = "$at", source = "TIMER", minutes = practice.timerMinutes,
                        minuteOfDay = it.minuteOfDay,
                    ),
                )
            }
        }
    }

    private fun DesktopComposeUiTest.addFromTemplate(picture: String, template: Str) {
        tap("$picture-list", hasContentDescription(texts.get(Str.practice_list_more_options)))
        tap("$picture-menu", button(Str.practice_list_add_practice))
        await(texts.get(Str.practice_editor_name_label))
        tap("$picture-new", button(Str.presets_title))
        tap("$picture-templates", button(template))
        tap("$picture-form", button(Str.practice_editor_save))
        waitUntil(timeoutMillis = SCREEN_WAIT) { hasNavigation() }
    }

    @Test
    fun `the film about the app`() {
        val ui = DesktopComposeUiTest(
            WIDTH.toInt(), HEIGHT.toInt(), density = Density(2f), useStandardTestDispatcherForComposition = false,
        )
        ui.runTest { ui.film() }
    }

    private fun DesktopComposeUiTest.film() {
        show(TestApp(folder.root, now = LocalTime(9, 0), relay = "ws://localhost:1")) { app ->
            runBlocking { app.fill() }
            val state = DesktopState(app.reminders, app.scope, inTray = false)
            setContent { Themed { WindowContent(app.graph, app.parts, state, BackHandlers(), app.viewModels) } }
            finishOnboarding()
            tap("practices", entry(MainScreen.REMINDERS))
            tap("reminders", entry(MainScreen.STATISTICS))
            tap("statistics", entry(MainScreen.PRACTICES))

            addFromTemplate("zazen", Str.preset_zazen)
            open(MainScreen.PRACTICES)
            tap("zazen-added", button(Str.preset_zazen))
            tap("zazen-page", button(Str.timer_begin))
            await(texts.get(Str.timer_stop))
            picture("guide-sitting-start")
            val store = app.graph.sittingStore
            val running = checkNotNull(store.running.value)
            store.setRunning(running.copy(endAt = running.endAt - 10.minutes.inWholeMilliseconds))
            await("15:00")
            picture("guide-sitting-middle")
            store.setRunning(running.copy(endAt = running.endAt - running.minutes * 1.minutes.inWholeMilliseconds))
            val done = hasContentDescription(texts.get(Str.sitting_done))
            waitUntil(timeoutMillis = SCREEN_WAIT) { onAllNodes(done).fetchSemanticsNodes().isNotEmpty() }
            tap("sitting-done", button(Str.timer_close))
            waitUntil(timeoutMillis = SCREEN_WAIT) { hasNavigation() }

            open(MainScreen.PRACTICES)
            addFromTemplate("mantra", Str.preset_avalokiteshvara)
            open(MainScreen.PRACTICES)
            tap("mantra-added", button(Str.preset_avalokiteshvara))
            tap("mantra-page", button(Str.mantras_counter))
            await(texts.get(Str.mantras_counter_hint_tap))
            click(texts.get(Str.action_dismiss))
            waitUntil(timeoutMillis = SCREEN_WAIT) { isGone(texts.get(Str.mantras_counter_hint_tap)) }
            for (count in 0..MANTRAS_PER_MALA) {
                if (count > 0) onAllNodes(isRoot()).onLast().performTouchInput { down(center); up() }
                if (count < MANTRAS_PER_MALA) await("$count") else awaitPart(texts.get(Str.mantra_today, "1 málá"))
                if (count in 0..5 || count >= MANTRAS_PER_MALA - 3) picture("guide-count-$count")
            }
            place("count-back", hasContentDescription(texts.get(Str.action_back)))
            onAllNodes(hasContentDescription(texts.get(Str.action_back))).onLast().performClick()
            awaitPart(texts.get(Str.mantra_today, "1 málá"))
            tap("mala-page", button(Str.mantras_add_one))
            awaitPart(texts.get(Str.mantra_today, "2 málá"))
            tap("mala-added", entry(MainScreen.STATISTICS))
            await(texts.get(Str.preset_avalokiteshvara))
            tap("statistics-after", button(Str.preset_avalokiteshvara))
            tap("statistics-mantra", hasText(texts.get(Str.menu_more)) and isSelectable())

            tap("more", button(Str.sync_title))
            tap("sync", button(Str.sync_show_code))
            val image = hasContentDescription(texts.get(Str.sync_code_image))
            place("sync-code", image)
            val code = checkNotNull(runBlocking { app.graph.sync.pairing.first() }).code
            place("sync-code", hasText(code))
            picture("guide-sync-code")
        }
        File(System.getProperty("tawa.screens"), "guide.txt").writeText(places.joinToString("\n"))
    }
}
