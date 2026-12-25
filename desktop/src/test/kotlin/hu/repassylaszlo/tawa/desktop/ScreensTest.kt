package hu.repassylaszlo.tawa.desktop

import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isOff
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.test.swipeUp
import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import hu.repassylaszlo.tawa.core.ui.AppLanguage
import hu.repassylaszlo.tawa.core.ui.MainScreen
import hu.repassylaszlo.tawa.core.ui.platform.BackHandlers
import hu.repassylaszlo.tawa.core.ui.platform.localizedDateFormat
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.domain.model.PracticeType
import hu.repassylaszlo.tawa.practice.CustomColorDialog
import hu.repassylaszlo.tawa.practice.PRACTICE_COLOR_HUE_SLIDER_TEST_TAG
import hu.repassylaszlo.tawa.practice.PracticePreset
import hu.repassylaszlo.tawa.reminding.GongSound
import hu.repassylaszlo.tawa.reminding.IntervalGong
import hu.repassylaszlo.tawa.reminding.SittingMoment
import hu.repassylaszlo.tawa.reminding.SittingText
import hu.repassylaszlo.tawa.reminding.SittingTextChoice
import hu.repassylaszlo.tawa.reminding.TIMER_LENGTH_FIELD_TEST_TAG
import hu.repassylaszlo.tawa.reminding.TIMER_LENGTH_WHEEL_TEST_TAG
import hu.repassylaszlo.tawa.update.Release
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.awt.image.BufferedImage
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A colour of the earlier picker, which had more sliders. */
private const val BROWN = 0xFF8A6A4F.toInt()
private const val LEMON_YELLOW = 0xFFFFFF00.toInt()

/** 60 of 360 degrees. */
private const val YELLOW_PLACE = 1f / 6

/** Goes through the app as its user would, and leaves pictures of the screens in `out/desktopScreens`. */
@OptIn(ExperimentalTestApi::class)
class ScreensTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `from the first start to an answered reminder`() = runDesktopComposeUiTest(width = 460, height = 780) {
        show(TestApp(folder.root, now = LocalTime.of(20, 0))) { app ->
            app.graph.settings.setLanguage(AppLanguage.HUNGARIAN)
            val state = DesktopState(app.graph, app.scope, inTray = false)
            setContent { Themed { WindowContent(app.graph, state, BackHandlers()) } }

            finishOnboarding()
            runBlocking {
                app.graph.presetCreator.create(PracticePreset.TAWA)
                app.graph.presetCreator.create(PracticePreset.AVALOKITESHVARA)
            }
            await(texts.get(Str.today_section_later))
            picture("reminders")
            click("TAWA")
            onNodeWithContentDescription(texts.get(Str.today_collapse)).assertExists()
            picture("reminders-open")
            click("TAWA")
            onNodeWithContentDescription(texts.get(Str.today_expand)).assertExists()
            val previousDay = onNodeWithContentDescription(texts.get(Str.today_previous_day))
            previousDay.performClick()
            picture("reminders-past")
            click(texts.get(Str.today_back_to_today))
            onNodeWithText(texts.get(Str.today_back_to_today)).assertDoesNotExist()
            // This app has no relay, so nothing to sync with.
            for (screen in MainScreen.entries.drop(1) - MainScreen.SYNC) {
                open(screen)
                picture(screen.name.lowercase())
            }
            onNodeWithText(texts.get(Str.about_author_name)).assertExists()
            click(texts.get(Str.about_licences))
            onNodeWithText("Copyright (C) 2026 Laszlo Repassy", substring = true).assertExists()
            picture("licences")
            onNodeWithContentDescription(texts.get(Str.action_back)).performClick()
            open(MainScreen.REMINDERS)
            onNodeWithContentDescription(texts.get(Str.practice_list_more_options)).performClick()
            picture("reminders-more")
            click(texts.get(Str.today_reminder_settings))
            picture("reminder-settings")
            click(texts.own.pause)
            waitUntil(timeoutMillis = SCREEN_WAIT) { app.graph.settings.choices.value.paused }

            runBlocking {
                app.tick()
                app.tick(LocalTime.of(20, 30))
            }
            assertEquals(listOf(texts.get(Str.preset_avalokiteshvara)), app.shown)
            state.actions.onYes(app.graph.notices.shown.value.single())
            onNode(hasSetTextAction()).performTextInput("3")
            picture("mala-question")
            click(texts.get(Str.mala_count_save))
            waitUntil(timeoutMillis = SCREEN_WAIT) { app.shown.isEmpty() }
            val practices = runBlocking { app.graph.database.practiceDao().findAllSnapshot() }
            val mantra = practices.single { it.practiceType == "COUNT" }
            assertEquals(3, runBlocking { app.entries(mantra.id) }.single().value)
        }
    }

    @Suppress("LongMethod")
    @Test
    fun `a yes to a sitting opens the running timer`() = runDesktopComposeUiTest(width = 460, height = 780) {
        show(TestApp(folder.root, now = LocalTime.of(20, 0))) { app ->
            val id = runBlocking { app.addPractice("Shiné", LocalTime.of(20, 10)) }
            runBlocking {
                app.tick()
                app.tick(LocalTime.of(20, 10))
            }
            val state = DesktopState(app.graph, app.scope, inTray = false)
            setContent { Themed { WindowContent(app.graph, state, BackHandlers()) } }
            finishOnboarding()
            runBlocking { SittingText.entries.forEach { app.graph.sittingSettings.setTextShown(it, true) } }
            state.actions.onYes(app.graph.notices.shown.value.single())
            // The time runs from the first moment, with the text open.
            val prayer = texts.get(Str.sitting_opening_default)
            await(prayer)
            await(texts.get(Str.timer_stop))
            waitUntil(timeoutMillis = SCREEN_WAIT) { !hasNavigation() }
            val store = app.graph.sittingStore
            assertEquals(5, store.running.value?.minutes)
            picture("sitting-opening")
            click(texts.get(Str.sitting_opening))
            waitUntil(timeoutMillis = SCREEN_WAIT) { isGone(prayer) }
            picture("sitting")
            click(texts.get(Str.sitting_opening))
            await(prayer)
            assertEquals("COMPLETED", runBlocking { app.entries(id) }.single().status)
            assertEquals(emptyList(), app.shown)

            // In the last minute the dedication can be opened, in the place of the prayer.
            val dedication = texts.get(Str.sitting_dedication)
            onNodeWithText(dedication).assertDoesNotExist()
            val running = checkNotNull(store.running.value)
            store.setRunning(running.copy(endAt = running.endAt - Duration.ofSeconds(4 * 60 + 5).toMillis()))
            await(dedication)
            onNodeWithText(texts.get(Str.sitting_dedication_default)).assertDoesNotExist()
            click(dedication)
            await(texts.get(Str.sitting_dedication_default))
            onNodeWithText(prayer).assertDoesNotExist()
            picture("sitting-dedication")

            // Its time is up.
            store.setRunning(running.copy(endAt = running.endAt - Duration.ofMinutes(6).toMillis()))
            waitUntil(timeoutMillis = SCREEN_WAIT) {
                onAllNodes(hasContentDescription(texts.get(Str.sitting_done))).fetchSemanticsNodes().isNotEmpty()
            }
            onNodeWithText(texts.get(Str.sitting_dedication_default)).assertExists()
            onNode(hasSetTextAction()).performTextInput("Nyugodt, tiszta ülés.")
            waitUntil(timeoutMillis = SCREEN_WAIT) { runBlocking { app.entries(id) }.single().note != null }
            picture("sitting-done")
            // The time sat after the end can be added.
            val addOvertime = texts.get(Str.sitting_add_overtime, 1)
            await(addOvertime)
            val sat = checkNotNull(runBlocking { app.entries(id) }.single().minutes)
            click(addOvertime)
            waitUntil(timeoutMillis = SCREEN_WAIT) { runBlocking { app.entries(id) }.single().minutes == sat + 1 }
            onNode(hasSetTextAction()).performTextInput(" Este.")
            click(texts.get(Str.timer_close))
            // Back on the reminders, where it was started from.
            await(texts.get(Str.menu_reminders))
            onNodeWithText(texts.get(Str.timer_begin)).assertDoesNotExist()
            waitUntil(timeoutMillis = SCREEN_WAIT) {
                runBlocking { app.entries(id) }.single().note == "Nyugodt, tiszta ülés. Este."
            }
            open(MainScreen.STATISTICS)
            await("Nyugodt, tiszta ülés. Este.")
            picture("statistics-note")
            open(MainScreen.EXPORT)
            await(texts.get(Str.markdown_export_title))
            await(texts.get(Str.portability_export_action))
            onNodeWithContentDescription(texts.get(Str.action_back)).performClick()
            click(texts.get(Str.menu_statistics))
            await("Nyugodt, tiszta ülés. Este.")
            onNodeWithContentDescription(texts.get(Str.stats_change_minutes)).performClick()
            onNode(hasSetTextAction()).performTextReplacement("25")
            picture("sitting-minutes")
            click(texts.get(Str.mala_count_save))
            waitUntil(timeoutMillis = SCREEN_WAIT) { runBlocking { app.entries(id) }.single().minutes == 25 }
            click(texts.get(Str.stats_view_weeks))
            await("2026. dec. 21. – 2026. dec. 27.")
            onNodeWithText("Nyugodt, tiszta ülés. Este.").assertDoesNotExist()
            picture("statistics-weeks")
            click(texts.get(Str.stats_view_months))
            await("2026. december")
            picture("statistics-months")
            click(texts.get(Str.stats_view_calendar))
            await(texts.get(Str.stats_calendar_hint))
            onNodeWithContentDescription(localizedDateFormat("yMMMMEEEEd", texts.locale).format(TODAY)).performClick()
            await("Nyugodt, tiszta ülés. Este.")
            picture("statistics-calendar")
            onNodeWithContentDescription(texts.get(Str.stats_change_minutes)).performClick()
            onNode(hasSetTextAction()).performTextReplacement("30")
            click(texts.get(Str.mala_count_save))
            waitUntil(timeoutMillis = SCREEN_WAIT) { runBlocking { app.entries(id) }.single().minutes == 30 }
        }
    }

    @Test
    fun `what is only done or not is ticked, taken back and answered without a timer`() =
        runDesktopComposeUiTest(width = 460, height = 780) {
            show(TestApp(folder.root, now = LocalTime.of(20, 0))) { app ->
                val evening = LocalTime.of(20, 10)
                val id = runBlocking {
                    app.graph.presetCreator.createDefault()
                    app.addPractice("Taichi", evening, type = "UNTIMED")
                }
                val state = DesktopState(app.graph, app.scope, inTray = false)
                setContent { Themed { WindowContent(app.graph, state, BackHandlers()) } }
                finishOnboarding()
                await("Taichi")
                val movement = runBlocking { app.graph.database.practiceDao().findAllSnapshot() }.single { it.id != id }
                val yes = hasContentDescription(texts.get(Str.today_answer_yes_a11y, movement.name))
                waitUntil(timeoutMillis = SCREEN_WAIT) { onAllNodes(yes).fetchSemanticsNodes().isNotEmpty() }
                assertEquals("UNTIMED", movement.practiceType)
                picture("untimed")
                onNode(yes).performClick()
                await(texts.get(Str.practice_note_title))
                // It is recorded already, whatever becomes of the question.
                waitUntil(timeoutMillis = SCREEN_WAIT) { runBlocking { app.entries(movement.id) }.isNotEmpty() }
                onNode(hasSetTextAction()).performTextInput("Napüdvözlet")
                picture("untimed-note")
                click(texts.get(Str.mala_count_save))
                waitUntil(timeoutMillis = SCREEN_WAIT) {
                    runBlocking { app.entries(movement.id) }.single().note == "Napüdvözlet"
                }
                waitUntil(timeoutMillis = SCREEN_WAIT) { onAllNodes(yes).fetchSemanticsNodes().isEmpty() }
                assertEquals(null, runBlocking { app.entries(movement.id) }.single().minutes)
                picture("untimed-done")
                click(movement.name)
                click(texts.get(Str.today_answer_not_answered))
                waitUntil(timeoutMillis = SCREEN_WAIT) { onAllNodes(yes).fetchSemanticsNodes().isNotEmpty() }
                assertTrue(runBlocking { app.entries(movement.id) }.none { it.status == "COMPLETED" })

                runBlocking {
                    app.tick()
                    app.tick(evening)
                }
                state.actions.onYes(app.graph.notices.shown.value.single())
                waitUntil(timeoutMillis = SCREEN_WAIT) { runBlocking { app.entries(id) }.isNotEmpty() }
                val entry = runBlocking { app.entries(id) }.single()
                assertEquals("COMPLETED" to null, entry.status to entry.minutes)
                assertEquals(emptyList(), app.shown)
                assertEquals(null, app.graph.sittingStore.running.value)
                open(MainScreen.STATISTICS)
                await(texts.get(Str.stats_done))
                picture("untimed-statistics")
            }
        }

    @Test
    fun `malas are added to an earlier day and changed there`() = runDesktopComposeUiTest(width = 460, height = 780) {
        show(TestApp(folder.root, now = LocalTime.of(20, 0))) { app ->
            val state = DesktopState(app.graph, app.scope, inTray = false)
            setContent { Themed { WindowContent(app.graph, state, BackHandlers()) } }
            finishOnboarding()
            runBlocking { app.graph.presetCreator.create(PracticePreset.AVALOKITESHVARA) }
            await(texts.get(Str.today_section_later))
            val practices = runBlocking { app.graph.database.practiceDao().findAllSnapshot() }
            val id = practices.single { it.practiceType == "COUNT" }.id
            suspend fun malas() = app.entries(id).associate { it.date to it.value }
            open(MainScreen.MANTRAS)
            onNodeWithContentDescription(texts.get(Str.practice_list_more_options)).performClick()
            click(texts.get(Str.mantras_change))
            onNode(hasSetTextAction()).performTextInput("7")
            await(texts.get(Str.mantras_new_total, "7 málá"))
            picture("malas-of-a-day")
            click(texts.get(Str.mala_count_day, texts.get(Str.mala_count_today)))
            picture("day-picker")
            val yesterday = TODAY.minusDays(1)
            onNode(dayCell(yesterday)).performClick()
            click(texts.get(Str.action_ok))
            // The other day has its own number.
            await(texts.get(Str.mantras_new_total, "0 málá"))
            onNodeWithText(texts.get(Str.practice_editor_decrement)).assertIsNotEnabled()
            onNode(hasSetTextAction()).performTextInput("3")
            click(texts.get(Str.practice_editor_increment))
            picture("malas-of-an-earlier-day")
            click(texts.get(Str.mala_count_save))
            waitUntil(timeoutMillis = SCREEN_WAIT) { runBlocking { malas() } == mapOf(yesterday.toString() to 4) }

            onNodeWithText("4 málá").performClick()
            picture("mantra-counter")
            onNodeWithContentDescription(texts.get(Str.mantras_days)).performClick()
            waitForIdle()
            picture("mantra-days")
            onNode(hasText("4 málá", substring = true)).performClick()
            onNode(hasSetTextAction()).performTextReplacement("2")
            click(texts.get(Str.mala_count_save))
            waitUntil(timeoutMillis = SCREEN_WAIT) { runBlocking { malas() } == mapOf(yesterday.toString() to 2) }
            await("2 málá")

            // The malas from before the app are in the total, but on no day.
            // From the days to the counter, and from there to the list.
            repeat(2) {
                onNodeWithContentDescription(texts.get(Str.action_back)).performClick()
                waitForIdle()
            }
            onNodeWithContentDescription(texts.get(Str.practice_list_more_options)).performClick()
            picture("mantra-menu")
            click(texts.get(Str.mantras_settings))
            await(texts.get(Str.practice_editor_earlier_malas_hint))
            val earlier = onNode(hasSetTextAction() and hasText(texts.get(Str.practice_editor_earlier_malas)))
            earlier.performScrollTo().performTextInput("50000")
            picture("earlier-malas")
            click(texts.get(Str.practice_editor_save))
            waitUntil(timeoutMillis = SCREEN_WAIT) {
                runBlocking { app.graph.database.practiceDao().findById(id)?.malaOffset } == 50_000
            }
            assertEquals(mapOf(yesterday.toString() to 2), runBlocking { malas() })
        }
    }

    @Test
    fun `a later build of the installed version is called a corrected one`() = runDesktopComposeUiTest {
        val properties = mapOf("jpackage.app-version" to "$TODAY", "tawa.build-time" to "2026-12-23T08:00:00Z")
        properties.forEach(System::setProperty)
        try {
            val release = Release("Tawa $TODAY", "Build time: 2026-12-23T11:00:00Z")
            show(TestApp(folder.root, now = LocalTime.of(20, 0), release = { release })) { app ->
                val state = DesktopState(app.graph, app.scope, inTray = false)
                setContent { Themed { WindowContent(app.graph, state, BackHandlers()) } }
                finishOnboarding()
                runBlocking { app.graph.presetCreator.create(PracticePreset.TAWA) }
                await(texts.get(Str.update_banner_same_version, TODAY.toString()))
            }
        } finally {
            properties.keys.forEach(System::clearProperty)
        }
    }

    @Test
    fun `a new version is told about until closed`() = runDesktopComposeUiTest(width = 460, height = 780) {
        val property = "jpackage.app-version"
        System.setProperty(property, TODAY.minusDays(3).toString())
        try {
            show(TestApp(folder.root, now = LocalTime.of(20, 0), release = { Release("Tawa $TODAY") })) { app ->
                val state = DesktopState(app.graph, app.scope, inTray = false)
                setContent { Themed { WindowContent(app.graph, state, BackHandlers()) } }
                finishOnboarding()
                runBlocking { app.graph.presetCreator.create(PracticePreset.TAWA) }
                val notice = texts.get(Str.update_banner, TODAY.toString())
                await(notice)
                picture("update-notice")
                open(MainScreen.TIMER)
                onNodeWithText(notice).assertDoesNotExist()
                open(MainScreen.SETTINGS)
                onNodeWithText(notice).assertExists()
                picture("update-notice-settings")
                val switch = onNodeWithText(texts.get(Str.settings_update_check))
                switch.performScrollTo().performClick()
                waitUntil(timeoutMillis = SCREEN_WAIT) { onAllNodes(hasText(notice)).fetchSemanticsNodes().isEmpty() }
                switch.performClick()
                await(notice)
                click(texts.get(Str.action_dismiss))
                waitUntil(timeoutMillis = SCREEN_WAIT) { onAllNodes(hasText(notice)).fetchSemanticsNodes().isEmpty() }
                open(MainScreen.REMINDERS)
                onNodeWithText(notice).assertDoesNotExist()
            }
        } finally {
            System.clearProperty(property)
        }
    }

    @Suppress("LongMethod")
    @Test
    fun `the optional parts of a sitting and the goal of a mantra are set, and shown`() =
        runDesktopComposeUiTest(width = 460, height = 780) {
            show(TestApp(folder.root, now = LocalTime.of(20, 0))) { app ->
                val state = DesktopState(app.graph, app.scope, inTray = false)
                setContent { Themed { WindowContent(app.graph, state, BackHandlers()) } }
                finishOnboarding()
                runBlocking { app.graph.presetCreator.create(PracticePreset.AVALOKITESHVARA) }
                await(texts.get(Str.today_section_later))
                val practices = runBlocking { app.graph.database.practiceDao().findAllSnapshot() }
                val id = practices.single { it.practiceType == "COUNT" }.id

                open(MainScreen.SETTINGS)
                onNodeWithText(texts.get(Str.sitting_settings)).performScrollTo().performClick()
                waitForIdle()
                picture("sitting-settings")
                onNodeWithText(texts.get(Str.settings_sitting_interval)).performScrollTo().performClick()
                picture("interval-gong")
                click(texts.get(Str.settings_sitting_interval_halfway))
                waitUntil(timeoutMillis = SCREEN_WAIT) {
                    runBlocking { app.graph.sittingSettings.intervalGong.first() } == IntervalGong.HALFWAY
                }
                await(texts.get(Str.settings_sitting_interval_halfway))
                onNodeWithText(texts.get(Str.settings_sitting_sound_start)).performScrollTo().performClick()
                click(texts.get(Str.gong_sound_large_bowl))
                picture("sitting-sound")
                click(texts.get(Str.action_ok))
                onNodeWithText(texts.get(Str.settings_sitting_sound_end)).performScrollTo().performClick()
                click(texts.get(Str.gong_sound_tingsha))
                click(texts.get(Str.action_ok))
                waitUntil(timeoutMillis = SCREEN_WAIT) {
                    runBlocking { app.graph.sittingSettings.sounds.first() } ==
                        mapOf(SittingMoment.START to GongSound.LARGE_BOWL, SittingMoment.END to GongSound.TINGSHA)
                }
                await(texts.get(Str.gong_sound_tingsha))
                picture("settings-sitting")
                for (switch in listOf(Str.settings_opening, Str.settings_dedication)) {
                    onNodeWithText(texts.get(switch)).performScrollTo().performClick()
                }
                val wording = texts.get(Str.settings_dedication_text)
                await(wording)
                onNodeWithText(wording).performScrollTo()
                picture("settings-texts")
                onNodeWithText(wording).performClick()
                onNode(hasSetTextAction()).performTextReplacement("Minden lény javára.")
                picture("dedication-text")
                click(texts.get(Str.mala_count_save))
                waitUntil(timeoutMillis = SCREEN_WAIT) {
                    runBlocking { app.graph.sittingSettings.texts.first() } == mapOf(
                        SittingText.OPENING to SittingTextChoice(true),
                        SittingText.DEDICATION to SittingTextChoice(true, "Minden lény javára."),
                    )
                }
                onNodeWithContentDescription(texts.get(Str.action_back)).performClick()
                waitForIdle()
                onNode(hasScrollToNodeAction()).performScrollToNode(hasText(texts.get(Str.auto_backup_title)))
                picture("settings-data")
                click(texts.get(Str.export_title))
                await(texts.get(Str.portability_export_action))

                open(MainScreen.MANTRAS)
                onNodeWithContentDescription(texts.get(Str.practice_list_more_options)).performClick()
                click(texts.get(Str.mantras_settings))
                await(texts.get(Str.practice_editor_mantra_goal_hint))
                val goal = onNode(hasSetTextAction() and hasText(texts.get(Str.practice_editor_mantra_goal)))
                goal.performScrollTo().performTextInput("111111")
                picture("mantra-goal")
                click(texts.get(Str.practice_editor_save))
                waitUntil(timeoutMillis = SCREEN_WAIT) {
                    runBlocking { app.graph.database.practiceDao().findById(id)?.mantraGoal } == 111_111
                }
                val progress = hasText("/ 111", substring = true)
                waitUntil(timeoutMillis = SCREEN_WAIT) { onAllNodes(progress).fetchSemanticsNodes().isNotEmpty() }
                picture("mantra-of-goal")
            }
        }

    @Test
    fun `the length and the practice of a free sitting are chosen before it`() =
        runDesktopComposeUiTest(width = 460, height = 780) {
            show(TestApp(folder.root, now = LocalTime.of(20, 0))) { app ->
                runBlocking { app.addPractice("Shiné") }
                val id = runBlocking { app.addPractice("Tonglen") }
                val state = DesktopState(app.graph, app.scope, inTray = false)
                setContent { Themed { WindowContent(app.graph, state, BackHandlers()) } }
                finishOnboarding()
                await("Tonglen")
                open(MainScreen.TIMER)
                val dots = onNodeWithContentDescription(texts.get(Str.practice_list_more_options))
                dots.performClick()
                click(texts.get(Str.sitting_settings))
                await(texts.get(Str.sitting_settings_applies))
                onNodeWithContentDescription(texts.get(Str.action_back)).performClick()
                await(texts.get(Str.timer_begin))

                click(texts.get(Str.timer_practice))
                picture("timer-practice")
                click("Tonglen")
                click("5:00")
                await(texts.get(Str.timer_length))
                waitForIdle()
                picture("timer-length")
                click("20")
                await("20:00")
                waitUntil(timeoutMillis = SCREEN_WAIT) { isGone(texts.get(Str.timer_length)) }
                click("20:00")
                onNodeWithTag(TIMER_LENGTH_WHEEL_TEST_TAG).performTouchInput { swipeUp() }
                waitForIdle()
                onNodeWithText("20:00").assertDoesNotExist()
                onNodeWithTag(TIMER_LENGTH_FIELD_TEST_TAG).performTextReplacement("42")
                click(texts.get(Str.timer_length_done))
                await("42:00")
                waitUntil(timeoutMillis = SCREEN_WAIT) { isGone(texts.get(Str.timer_length)) }
                picture("timer-chosen")

                // Saved, changed, and brought back with one tap.
                dots.performClick()
                click(texts.get(Str.sitting_set_save))
                await(texts.get(Str.sitting_set_supporting))
                onNode(hasSetTextAction()).performTextReplacement("Este")
                picture("timer-set-save")
                click(texts.get(Str.mala_count_save))
                await("Este")
                runBlocking { app.graph.sittingSettings.setIntervalGong(IntervalGong.HALFWAY) }
                click("Tonglen")
                click(texts.get(Str.timer_practice_later))
                await(texts.get(Str.timer_practice))
                click("Este")
                await("Tonglen")
                waitUntil(timeoutMillis = SCREEN_WAIT) {
                    runBlocking { app.graph.sittingSettings.intervalGong.first() } == IntervalGong.OFF
                }
                picture("timer-set")
                dots.performClick()
                click(texts.get(Str.sitting_set_delete))
                waitForIdle()
                picture("timer-set-delete")
                onAllNodes(hasText("Este")).onLast().performClick()
                click(texts.get(Str.practice_list_delete))
                waitUntil(timeoutMillis = SCREEN_WAIT) { isGone("Este") }

                click(texts.get(Str.timer_begin))
                await(texts.get(Str.timer_stop))
                val store = app.graph.sittingStore
                val running = checkNotNull(store.running.value)
                assertEquals(42 to "Tonglen", running.minutes to running.name)
                store.setRunning(running.copy(endAt = running.endAt - Duration.ofMinutes(43).toMillis()))
                // Nothing is asked: it is known what it was.
                waitUntil(timeoutMillis = SCREEN_WAIT) { runBlocking { app.entries(id) }.isNotEmpty() }
                assertEquals(42, runBlocking { app.entries(id) }.single().minutes)
            }
        }

    @Test
    fun `a template fills the form of a new practice, and malas can have a note`() =
        runDesktopComposeUiTest(width = 460, height = 780) {
            show(TestApp(folder.root, now = LocalTime.of(20, 0))) { app ->
                val id = runBlocking { app.addPractice("Mani", type = "COUNT") }
                val state = DesktopState(app.graph, app.scope, inTray = false)
                setContent { Themed { WindowContent(app.graph, state, BackHandlers()) } }
                finishOnboarding()
                val yes = hasContentDescription(texts.get(Str.today_answer_yes_a11y, "Mani"))
                waitUntil(timeoutMillis = SCREEN_WAIT) { onAllNodes(yes).fetchSemanticsNodes().isNotEmpty() }
                onNode(yes).performClick()
                onAllNodes(hasSetTextAction())[0].performTextInput("2")
                onAllNodes(hasSetTextAction())[1].performTextInput("A stúpánál")
                picture("mala-note")
                click(texts.get(Str.mala_count_save))
                waitUntil(timeoutMillis = SCREEN_WAIT) {
                    runBlocking { app.entries(id) }.singleOrNull()?.let { it.value to it.note } == (2 to "A stúpánál")
                }

                waitForIdle()
                onNodeWithContentDescription(texts.get(Str.practice_list_more_options)).performClick()
                click(texts.get(Str.today_add_practice))
                await(texts.get(Str.practice_editor_name_label))
                assertTrue(!hasNavigation())
                click(texts.get(Str.presets_title))
                await(texts.get(Str.preset_guru_yoga))
                picture("templates")
                click(texts.get(Str.preset_zazen))
                val name = onNode(hasSetTextAction() and hasText(texts.get(Str.practice_editor_name_label)))
                name.assertTextContains(texts.get(Str.preset_zazen))
                picture("template-chosen")
                suspend fun practices() = app.graph.database.practiceDao().findAllSnapshot()
                assertEquals(listOf("Mani"), runBlocking { practices() }.map { it.name })
                name.performTextReplacement("Reggeli ülés")
                click(texts.get(Str.practice_editor_save))
                waitUntil(timeoutMillis = SCREEN_WAIT) { runBlocking { practices() }.size == 2 }
                val sitting = runBlocking { practices() }.single { it.id != id }
                assertEquals("Reggeli ülés" to 25, sitting.name to sitting.timerMinutes)
            }
        }

    private fun DesktopComposeUiTest.isGone(text: String) = onAllNodes(hasText(text)).fetchSemanticsNodes().isEmpty()

    /** The picker says the whole date of a day, in the language of the computer. */
    private fun dayCell(date: LocalDate) = SemanticsMatcher("the day $date") { node ->
        SemanticsActions.OnClick in node.config &&
            node.config.getOrNull(SemanticsProperties.Text).orEmpty()
                .any { Regex("""\b${date.dayOfMonth}\b""").containsMatchIn(it.text) && "${date.year}" in it.text }
    }

    @Test
    fun `the code to connect a device can be scanned`() = runDesktopComposeUiTest(width = 460, height = 780) {
        show(TestApp(folder.root, now = LocalTime.of(20, 0), relay = "ws://localhost:1")) { app ->
            val state = DesktopState(app.graph, app.scope, inTray = false)
            setContent { Themed(dark = true) { WindowContent(app.graph, state, BackHandlers()) } }
            finishOnboarding()
            runBlocking { app.graph.presetCreator.create(PracticePreset.TAWA) }
            openMore()
            picture("more-dark")
            val rows = listOf(
                Str.menu_statistics, Str.export_title, Str.sync_title, Str.menu_settings, Str.about_cookie, Str.menu_about,
            ).map { onNodeWithText(texts.get(it)).getBoundsInRoot().top }
            assertEquals(rows.sorted(), rows)
            open(MainScreen.SYNC)
            picture("sync")
            onNodeWithText(texts.get(Str.sync_show_code)).performScrollTo().performClick()
            val image = hasContentDescription(texts.get(Str.sync_code_image))
            waitUntil(timeoutMillis = SCREEN_WAIT) { onAllNodes(image).fetchSemanticsNodes().isNotEmpty() }
            picture("sync-code")
            val code = checkNotNull(runBlocking { app.graph.sync.pairing.first() }).code
            onNodeWithText(code).assertExists()
            assertEquals(code, onNode(image).captureToImage().toAwtImage().readQrCode())
            click(texts.get(Str.action_cancel))
            waitUntil(timeoutMillis = SCREEN_WAIT) { runBlocking { app.graph.sync.pairing.first() } == null }

            onNodeWithText(texts.get(Str.sync_enter_code)).performScrollTo().performClick()
            onNode(hasSetTextAction()).performTextInput(code)
            click(texts.get(Str.action_ok))
            await(texts.get(Str.sync_status_offline))
            picture("sync-paired")
            // The message would be in the way of the last row.
            val message = hasText(texts.get(Str.sync_joined))
            waitUntil(timeoutMillis = SCREEN_WAIT) { onAllNodes(message).fetchSemanticsNodes().isEmpty() }
            onNodeWithText(texts.get(Str.sync_disconnect)).performScrollTo().performClick()
            onAllNodes(hasText(texts.get(Str.sync_disconnect))).onLast().performClick()
            waitUntil(timeoutMillis = SCREEN_WAIT) { runBlocking { app.graph.sync.pairing.first() } == null }
        }
    }

    private fun BufferedImage.readQrCode(): String {
        val pixels = getRGB(0, 0, width, height, null, 0, width)
        val bitmap = BinaryBitmap(HybridBinarizer(RGBLuminanceSource(width, height, pixels)))
        return QRCodeReader().decode(bitmap).text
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

    @Test
    fun `the menu of the tray icon works with the mouse and with the keyboard`() {
        for (paused in listOf(true, false)) {
            runDesktopComposeUiTest(width = 288, height = 145) {
                val chosen = mutableListOf<String>()
                val actions = TrayMenuActions({ chosen += "open" }, { chosen += "pause $it" }, { chosen += "quit" })
                setContent { Themed(dark = paused) { TrayMenuContent(paused, actions) } }
                picture(if (paused) "tray-menu-dark" else "tray-menu")
                onNodeWithText(texts.own.pause).assert(isToggleable() and if (paused) isOn() else isOff())
                for (label in listOf(texts.own.open, texts.own.pause, texts.own.quit)) {
                    onNodeWithText(label).performClick()
                }
                assertEquals(listOf("open", "pause ${!paused}", "quit"), chosen)
            }
            runDesktopComposeUiTest(width = 288, height = 145) {
                val chosen = mutableListOf<String>()
                val actions = TrayMenuActions({ chosen += "open" }, { chosen += "pause $it" }, { chosen += "quit" })
                setContent { Themed { TrayMenuContent(paused, actions) } }
                waitForIdle()
                fun press(keys: List<Key>) = keys.forEach { key ->
                    onAllNodes(isRoot()).onLast().performKeyInput { pressKey(key) }
                    waitForIdle()
                }
                press(listOf(Key.Enter))
                assertEquals(emptyList(), chosen)
                press(listOf(Key.DirectionDown, Key.Enter, Key.DirectionDown, Key.Enter, Key.DirectionDown))
                if (!paused) picture("tray-menu-keyboard")
                press(listOf(Key.Enter, Key.DirectionUp, Key.Enter))
                assertEquals(listOf("open", "pause ${!paused}", "quit", "pause ${!paused}"), chosen)
            }
        }
    }

    @Test
    fun `lemon yellow can be chosen as a custom colour`() {
        for (dark in listOf(true, false)) {
            runDesktopComposeUiTest(width = 460, height = 420) {
                val chosen = mutableListOf<Int>()
                setContent { Themed(dark) { CustomColorDialog(BROWN, chosen::add, onDismiss = {}) } }
                val confirm = onNodeWithText(texts.get(Str.practice_editor_color_custom_confirm))
                confirm.performClick()
                onNodeWithTag(PRACTICE_COLOR_HUE_SLIDER_TEST_TAG)
                    .performSemanticsAction(SemanticsActions.SetProgress) { it(YELLOW_PLACE) }
                waitForIdle()
                picture(if (dark) "custom-colour-dark" else "custom-colour")
                confirm.performClick()
                assertEquals(listOf(BROWN, LEMON_YELLOW), chosen)
            }
        }
    }
}
