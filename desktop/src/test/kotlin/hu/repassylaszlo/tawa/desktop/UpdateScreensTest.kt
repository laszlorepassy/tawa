package hu.repassylaszlo.tawa.desktop

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.runDesktopComposeUiTest
import hu.repassylaszlo.tawa.core.ui.MainScreen
import hu.repassylaszlo.tawa.core.ui.platform.BackHandlers
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.domain.minusDays
import hu.repassylaszlo.tawa.practice.PracticePreset
import hu.repassylaszlo.tawa.update.Release
import hu.repassylaszlo.tawa.update.ReleaseFile
import kotlin.test.Test
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalTime
import org.junit.Rule
import org.junit.rules.TemporaryFolder

/** The notice of a new version. */
@OptIn(ExperimentalTestApi::class)
class UpdateScreensTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `a new version is installed from its notice, and by itself unless that is turned off`() =
        runDesktopComposeUiTest(width = 460, height = 780) {
            val property = "jpackage.app-version"
            System.setProperty(property, TODAY.minusDays(3).toString())
            try {
                val installer = FakeInstaller()
                val file = ReleaseFile("tawa-$TODAY.bin", "http://localhost:1/", "00", uploaded = 0)
                val release = Release("Tawa $TODAY", files = listOf(file))
                val folder = folder.root
                show(TestApp(folder, LocalTime(20, 0), release = { release }, installer = installer)) { app ->
                    val state = DesktopState(app.reminders, app.scope, inTray = false)
                    setContent { Themed { WindowContent(app.graph, app.parts, state, BackHandlers(), app.viewModels) } }
                    finishOnboarding()
                    runBlocking { app.graph.presetCreator.create(PracticePreset.TAWA) }
                    await(texts.get(Str.update_banner, TODAY.toString()))
                    await(texts.get(Str.update_banner_install))
                    picture("update-notice-install")
                    open(MainScreen.SETTINGS)
                    onNodeWithText(texts.get(Str.settings_update_automatic_supporting)).performScrollTo()
                    picture("update-automatic-settings")
                    onNodeWithText(texts.get(Str.settings_update_automatic)).performClick()
                    waitUntil(timeoutMillis = SCREEN_WAIT) {
                        runBlocking { !app.graph.updates.check.first().isAutomatic }
                    }
                    // The file cannot be downloaded, so it has to be done by hand.
                    click(texts.get(Str.update_banner_install))
                    await(texts.get(Str.update_banner_action))
                }
            } finally {
                System.clearProperty(property)
            }
        }

    @Test
    fun `a new version is told about until closed`() = runDesktopComposeUiTest(width = 460, height = 780) {
        val property = "jpackage.app-version"
        System.setProperty(property, TODAY.minusDays(3).toString())
        try {
            show(TestApp(folder.root, now = LocalTime(20, 0), release = { Release("Tawa $TODAY") })) { app ->
                val state = DesktopState(app.reminders, app.scope, inTray = false)
                setContent { Themed { WindowContent(app.graph, app.parts, state, BackHandlers(), app.viewModels) } }
                finishOnboarding()
                runBlocking { app.graph.presetCreator.create(PracticePreset.TAWA) }
                val notice = texts.get(Str.update_banner, TODAY.toString())
                await(notice)
                picture("update-notice")
                click(texts.get(Str.preset_tawa))
                await(texts.get(Str.timer_begin))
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
}
