package hu.repassylaszlo.tawa.core.ui

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.id
import hu.repassylaszlo.tawa.core.ui.theme.TawaTheme
import hu.repassylaszlo.tawa.practice.PracticePreset
import hu.repassylaszlo.tawa.practice.PracticeRepositoryTestFixture
import hu.repassylaszlo.tawa.reminding.QuickSetting
import hu.repassylaszlo.tawa.tracking.TodayRoute
import hu.repassylaszlo.tawa.tracking.awaitRows
import hu.repassylaszlo.tawa.tracking.todayViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * On a 360dp wide phone, in both languages and with text up to twice its size, no word may be broken into
 * letters, every label of the navigation bar stays on one line, and the three buttons of a reminder time stay alike in one row.
 */
class NarrowScreenLayoutTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private var fontScale by mutableStateOf(1f)

    @Test
    fun reminders() = onEveryPhone({ SampleScreens.Reminders(banners = true) }) { context, phone ->
        val name = context.getString(PracticePreset.TAWA.practice.nameRes.id)
        val buttons = listOf(R.string.today_start_a11y, R.string.today_answer_no_a11y, R.string.today_answer_yes_a11y)
            .map { nodes(hasContentDescription(context.getString(it, name))).first() }
        assertEquals("$phone: sizes", 1, buttons.map { it.size }.distinct().size)
        assertEquals("$phone: one row", 1, buttons.map { it.positionInRoot.y }.distinct().size)
        buttons.zipWithNext { left, right ->
            assertTrue("$phone: overlap", left.positionInRoot.x + left.size.width <= right.positionInRoot.x)
        }
        assertTrue("$phone: off screen", buttons.last().run { positionInRoot.x + size.width } <= WIDTH_DP * DENSITY)
    }

    @Test
    fun more() = onEveryPhone({ SampleScreens.More() }) { context, phone ->
        val (rows, bar) = MainScreen.entries.partition { it.isUnderMore }
        (bar.map { it.label } + Str.menu_more).forEach {
            val label = context.getString(it.id)
            assertOneLine(nodes(hasText(label)).first(), "$phone: $label")
        }
        // A row of the page has room below: with the largest text a long name may go on there, whole.
        rows.map { context.getString(it.label.id) }.forEach { label ->
            val row = nodes(hasText(label)).first()
            if (fontScale < LARGEST_TEXT) assertOneLine(row, "$phone: $label") else assertWhole(row, "$phone: $label")
        }
    }

    @Test
    fun timer() = onEveryPhone({ SampleScreens.Timer() }) { context, phone ->
        // The settings are read from a file, so the icons come a moment later.
        val first = context.getString(QuickSetting.entries.first().label.id)
        composeTestRule.waitUntil(5_000) { nodes(hasContentDescription(first, substring = true)).isNotEmpty() }
        val icons = QuickSetting.entries.map { it.label }
            .map { nodes(hasContentDescription(context.getString(it.id), substring = true)).first() }
        assertEquals("$phone: one row", 1, icons.map { it.positionInRoot.y }.distinct().size)
    }

    @Test
    fun runningTimer() = onEveryPhone({ SampleScreens.RunningTimer() }) { _, phone ->
        assertOneLine(nodes(hasText(":", substring = true)).single(), "$phone: time left")
    }

    @Test
    fun statistics() = onEveryPhone({ SampleScreens.Statistics() })

    @Test
    fun mantraPage() = onEveryPhone({ SampleScreens.MantraPage() }) { context, phone ->
        assertOneLine(nodes(hasText(context.getString(R.string.mantras_add_one))).single(), "$phone: one more mala")
    }

    @Test
    fun mantraCounter() = onEveryPhone({ SampleScreens.MantraCounter() }) { _, phone ->
        assertOneLine(nodes(hasText("45")).single(), "$phone: count")
    }

    @Test
    fun practiceOrder() = onEveryPhone({ SampleScreens.PracticeOrder() })

    @Test
    fun changeMalas() = onEveryPhone({ SampleScreens.ChangeMalas() }) { _, phone ->
        assertOneLine(nodes(hasSetTextAction()).single(), "$phone: malas of the day")
    }

    @Test
    fun settings() = onEveryPhone({ SampleScreens.Settings(AppLanguage.SYSTEM) })

    @Test
    fun about() = onEveryPhone({ SampleScreens.About() })

    @Test
    fun export() = onEveryPhone({ SampleScreens.Export() })

    @Test
    fun editor() = onEveryPhone({ SampleScreens.Editor(untouchedNew = true) })

    @Test
    fun mantraEditor() = onEveryPhone({ SampleScreens.MantraEditor() })

    @Test
    fun practices() = onEveryPhone({ SampleScreens.Practices() })

    @Test
    fun templates() = onEveryPhone({ SampleScreens.Templates() })

    @Test
    fun onboardingPermissions() = onEveryPhone({ SampleScreens.OnboardingPermissions() })

    /** Eight times leave no room beside the segments; the summary must not become a column of letters. */
    @Test
    fun aPracticeWithManyTimesKeepsItsSummaryInOneBlock() {
        val fixture = PracticeRepositoryTestFixture(ApplicationProvider.getApplicationContext())
        val viewModel = fixture.todayViewModel()
        runBlocking {
            listOf(PracticePreset.TAWA, PracticePreset.AVALOKITESHVARA).forEach { fixture.presetCreator.create(it) }
            viewModel.toggleExpanded(viewModel.awaitRows(2).rows.first().practiceId)
        }
        try {
            composeTestRule.setContent {
                CompositionLocalProvider(LocalDensity provides Density(DENSITY)) {
                    TawaTheme {
                        Box(Modifier.size(WIDTH_DP.dp, PHONE_HEIGHT_DP.dp)) {
                            TodayRoute(onStartSitting = { _, _ -> }, viewModel = viewModel)
                        }
                    }
                }
            }
            val summary = composeTestRule.onNodeWithContentDescription("0 done · goal: 8", substring = true, useUnmergedTree = true)
            val height = summary.fetchSemanticsNode().size.height / DENSITY
            assertTrue("The summary is $height dp high", height < SUMMARY_MAX_HEIGHT_DP)
        } finally {
            fixture.close()
        }
    }

    private fun onEveryPhone(screen: @Composable () -> Unit, check: (Context, String) -> Unit = { _, _ -> }) {
        var hungarian by mutableStateOf(false)
        composeTestRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(DENSITY, fontScale)) {
                TawaTheme {
                    // Taller than the device, so that lists lay out all their rows.
                    Box(Modifier.wrapContentSize(Alignment.TopStart, unbounded = true).size(WIDTH_DP.dp, HEIGHT_DP.dp)) {
                        if (hungarian) InHungarian(screen) else screen()
                    }
                }
            }
        }
        val context = ApplicationProvider.getApplicationContext<Context>()
        val broken = mutableListOf<String>()
        for (language in listOf(AppLanguage.ENGLISH, AppLanguage.HUNGARIAN)) {
            for (scale in listOf(1f, 1.3f, LARGEST_TEXT)) {
                hungarian = language == AppLanguage.HUNGARIAN
                fontScale = scale
                composeTestRule.waitForIdle()
                val phone = "$language x$scale"
                broken += brokenWords().map { "$phone: $it" }
                check(context.localized(language), phone)
            }
        }
        assertEquals("Broken words", emptyList<String>(), broken)
    }

    private fun assertOneLine(node: SemanticsNode, what: String) {
        val layout = requireNotNull(node.textLayout()) { "$what has no text" }
        assertEquals("$what: lines", 1, layout.lineCount)
        // Not hasVisualOverflow: that compares with the widest the text could have been.
        assertTrue("$what is cut off", layout.getLineRight(0) - layout.getLineLeft(0) <= layout.size.width + 1f)
    }

    private fun assertWhole(node: SemanticsNode, what: String) {
        val layout = requireNotNull(node.textLayout()) { "$what has no text" }
        assertTrue("$what: ${layout.lineCount} lines", layout.lineCount <= 2)
        assertTrue("$what is cut off", !layout.didOverflowHeight && !layout.isLineEllipsized(layout.lineCount - 1))
    }

    private fun nodes(matcher: SemanticsMatcher): List<SemanticsNode> =
        composeTestRule.onAllNodes(matcher, useUnmergedTree = true).fetchSemanticsNodes()

    /** Every text whose line ends inside a word, with that line's end marked. */
    private fun brokenWords(): List<String> =
        nodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)).mapNotNull { it.textLayout() }
            .flatMap { layout ->
                val text = layout.layoutInput.text.text
                (0 until layout.lineCount - 1).map(layout::getLineEnd)
                    .filter { it in 1 until text.length && text[it - 1].isLetterOrDigit() && text[it].isLetterOrDigit() }
                    .map { "${text.take(it)}|${text.drop(it)}" }
            }

    private fun SemanticsNode.textLayout(): TextLayoutResult? {
        val results = mutableListOf<TextLayoutResult>()
        config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results)
        return results.firstOrNull()
    }

    private companion object {
        const val DENSITY = 2.625f
        const val WIDTH_DP = 360
        const val LARGEST_TEXT = 2f
        const val HEIGHT_DP = 3_000
        const val PHONE_HEIGHT_DP = 800
        const val SUMMARY_MAX_HEIGHT_DP = 48
    }
}
