@file:OptIn(ExperimentalTestApi::class)

package hu.repassylaszlo.tawa.desktop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import hu.repassylaszlo.tawa.core.ui.MainScreen
import hu.repassylaszlo.tawa.core.ui.text.LocalTexts
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.theme.TawaTheme
import java.io.File
import javax.imageio.ImageIO

/** The longest wait for what a screen should show, in milliseconds. */
internal const val SCREEN_WAIT = 10_000L

/** How often, and for how long each time, a test lets the app finish at its end. */
private const val SETTLING_ROUNDS = 10
private const val SETTLING_MILLIS = 30L

/** What the tests of the screens share. */
internal val texts = WindowsTexts.HUNGARIAN

@Composable
internal fun Themed(dark: Boolean = false, content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalTexts provides texts) { TawaTheme(dark, content) }

/** The screens read again what was just written, and SQLite can crash when its database is closed meanwhile. */
internal inline fun DesktopComposeUiTest.show(app: TestApp, test: (TestApp) -> Unit) = app.use {
    try {
        test(app)
    } finally {
        repeat(SETTLING_ROUNDS) {
            waitForIdle()
            Thread.sleep(SETTLING_MILLIS)
        }
    }
}

internal fun DesktopComposeUiTest.await(text: String) = waitUntil(timeoutMillis = SCREEN_WAIT) {
    onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
}

internal fun DesktopComposeUiTest.click(text: String) {
    await(text)
    onNodeWithText(text).performClick()
    waitForIdle()
}

internal fun DesktopComposeUiTest.picture(name: String) {
    waitForIdle()
    val file = File(System.getProperty("tawa.screens"), "$name.png")
    file.parentFile.mkdirs()
    // A dialog is a root of its own, over the screen.
    ImageIO.write(onAllNodes(isRoot()).onLast().captureToImage().toAwtImage(), "png", file)
}

/** The first pages end on the menu, which is open over the reminders. */
internal fun DesktopComposeUiTest.finishOnboarding() {
    click(texts.get(Str.onboarding_action_finish))
    awaitMenu()
    chooseFromMenu(MainScreen.REMINDERS)
}

private fun menuItem(screen: MainScreen) = hasText(texts.get(screen.label)) and isSelectable()

/** The items are there while the menu is closed too, off the window; the first pages have no menu at all. */
internal fun DesktopComposeUiTest.isMenuOpen(): Boolean {
    val item = menuItem(MainScreen.ABOUT)
    return onAllNodes(item).fetchSemanticsNodes().isNotEmpty() && onNode(item).isDisplayed()
}

/** Until the menu is open, over [screen]. */
internal fun DesktopComposeUiTest.awaitMenu(screen: MainScreen = MainScreen.REMINDERS) {
    waitUntil(timeoutMillis = SCREEN_WAIT) { isMenuOpen() }
    onNode(menuItem(screen)).assertIsSelected()
}

internal fun DesktopComposeUiTest.chooseFromMenu(screen: MainScreen) {
    onNode(menuItem(screen)).performClick()
    waitForIdle()
}
