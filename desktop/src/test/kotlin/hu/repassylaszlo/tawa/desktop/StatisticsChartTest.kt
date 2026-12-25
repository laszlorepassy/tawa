package hu.repassylaszlo.tawa.desktop

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.runDesktopComposeUiTest
import hu.repassylaszlo.tawa.core.ui.MainScreen
import hu.repassylaszlo.tawa.core.ui.platform.BackHandlers
import hu.repassylaszlo.tawa.core.ui.platform.localizedDateFormat
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.tracking.MantraCounter
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale
import kotlin.test.Test

/** The chart of the statistics in the whole app. */
@OptIn(ExperimentalTestApi::class)
class StatisticsChartTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun date(skeleton: String, date: LocalDate) =
        localizedDateFormat(skeleton, Locale.forLanguageTag("hu")).format(date)

    private fun DesktopComposeUiTest.awaitDescription(text: String) = try {
        waitUntil(timeoutMillis = SCREEN_WAIT) {
            onAllNodes(hasContentDescription(text, substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
    } catch (e: ComposeTimeoutException) {
        val found = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription))
            .fetchSemanticsNodes().map { it.config[SemanticsProperties.ContentDescription] }
        throw AssertionError("No \"$text\" in $found", e)
    }

    @Test
    fun `the chart shows minutes, and only without any the malas`() =
        runDesktopComposeUiTest(width = 1200, height = 800) {
            show(TestApp(folder.root, now = LocalTime.of(20, 0))) { app ->
                val mantra = runBlocking { app.addPractice("Tara", type = "COUNT") }
                val counter = with(app.graph.database) { MantraCounter(this, mantraDao(), entryDao()) }
                runBlocking { counter.add(mantra, TODAY, 3) }
                val state = DesktopState(app.graph, app.scope, inTray = false)
                setContent { Themed { WindowContent(app.graph, state, BackHandlers()) } }
                finishOnboarding()
                open(MainScreen.STATISTICS)
                await(texts.get(Str.stats_chart_malas))
                awaitDescription("${date("yMMMMd", TODAY)}: 3 málá")

                val sat = runBlocking { app.addPractice("Shiné") }
                runBlocking { app.graph.entryWriter.addExtra(sat, TODAY.minusDays(1), minutes = 25) }
                await(texts.get(Str.stats_chart_minutes))
                awaitDescription("${date("yMMMMd", TODAY.minusDays(1))}: ${texts.get(Str.minutes_value, 25)}")
                click(texts.get(Str.stats_view_months))
                awaitDescription("${date("yMMMM", TODAY)}: ${texts.get(Str.minutes_value, 25)}")
                click(texts.get(Str.stats_view_calendar))
                waitUntil(timeoutMillis = SCREEN_WAIT) { isGone(texts.get(Str.stats_chart_minutes)) }
            }
        }
}
