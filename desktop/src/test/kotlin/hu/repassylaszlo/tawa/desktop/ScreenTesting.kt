@file:OptIn(ExperimentalTestApi::class)

package hu.repassylaszlo.tawa.desktop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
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

internal fun DesktopComposeUiTest.isGone(text: String) = onAllNodes(hasText(text)).fetchSemanticsNodes().isEmpty()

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

/** The first start asks nothing on a computer. An app without a practice begins with a new one, which is left here. */
internal fun DesktopComposeUiTest.finishOnboarding() {
    val name = texts.get(Str.practice_editor_name_label)
    val start = texts.get(Str.start_title)
    // Only the menu of a list with a practice has more than one thing; one that is still being read has no practice.
    val menu = hasContentDescription(texts.get(Str.practice_list_more_options))
    waitUntil(timeoutMillis = SCREEN_WAIT) {
        !isGone(name) || !isGone(start) || onAllNodes(menu).fetchSemanticsNodes().isNotEmpty()
    }
    if (!isGone(name) || !isGone(start)) onNodeWithContentDescription(texts.get(Str.action_back)).performClick()
    awaitScreen(MainScreen.PRACTICES)
}

/** The page of [practice], from the list. */
/** Waits for [sentence] within a longer text: the two totals of a mantra are in one paragraph. */
internal fun DesktopComposeUiTest.awaitPart(sentence: String) = waitUntil(timeoutMillis = SCREEN_WAIT) {
    onAllNodes(hasText(sentence, substring = true)).fetchSemanticsNodes().isNotEmpty()
}

/** Answers for [practice] in the dialog that a long press on its row in Reminders opens. */
internal fun DesktopComposeUiTest.answerByHand(practice: String, answer: Str) {
    await(practice)
    onNode(hasText(practice) and hasClickAction()).performTouchInput { longClick() }
    click(texts.get(answer))
}

internal fun DesktopComposeUiTest.openPractice(practice: String) {
    open(MainScreen.PRACTICES)
    click(practice)
    val edit = hasContentDescription(texts.get(Str.practice_edit))
    waitUntil(timeoutMillis = SCREEN_WAIT) {
        isGone(texts.get(Str.free_timer_supporting)) && onAllNodes(edit).fetchSemanticsNodes().isNotEmpty()
    }
}

/** One of the things under the three dots. */
internal fun DesktopComposeUiTest.chooseMore(item: Str) {
    onNodeWithContentDescription(texts.get(Str.practice_list_more_options)).performClick()
    click(texts.get(item))
}

/** An entry of the navigation; the title of a screen can be the same text. */
private fun entry(label: Str) = hasText(texts.get(label)) and isSelectable()

internal fun DesktopComposeUiTest.hasNavigation() = onAllNodes(entry(Str.menu_more)).fetchSemanticsNodes().isNotEmpty()

/** Until [screen] is the one that the navigation shows. */
internal fun DesktopComposeUiTest.awaitScreen(screen: MainScreen) {
    waitUntil(timeoutMillis = SCREEN_WAIT) { hasNavigation() }
    onNode(entry(if (screen.isUnderMore) Str.menu_more else screen.label)).assertIsSelected()
}

internal fun DesktopComposeUiTest.openMore() {
    onNode(entry(Str.menu_more)).performClick()
    waitForIdle()
}

internal fun DesktopComposeUiTest.open(screen: MainScreen) {
    if (screen.isUnderMore) {
        openMore()
        onNodeWithText(texts.get(screen.label)).performClick()
    } else {
        onNode(entry(screen.label)).performClick()
    }
    waitForIdle()
}

@OptIn(ExperimentalTestApi::class)
fun DesktopComposeUiTest.closeSheet() {
    onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.Dismiss)).onLast()
        .performSemanticsAction(SemanticsActions.Dismiss)
    waitForIdle()
}
