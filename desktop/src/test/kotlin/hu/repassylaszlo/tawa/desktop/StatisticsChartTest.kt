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
import hu.repassylaszlo.tawa.core.ui.text.AppLocale
import hu.repassylaszlo.tawa.core.ui.text.Plural
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.localizedDateFormat
import hu.repassylaszlo.tawa.domain.minusDays
import kotlin.test.Test
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import org.junit.Rule
import org.junit.rules.TemporaryFolder

/** The chart of the statistics in the whole app. */
@OptIn(ExperimentalTestApi::class)
class StatisticsChartTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun date(skeleton: String, date: LocalDate) =
        localizedDateFormat(skeleton, AppLocale("hu")).format(date)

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
    fun `the chart of a timed practice counts the sittings, and the minutes on request`() =
        runDesktopComposeUiTest(width = 1200, height = 800) {
            show(TestApp(folder.root, now = LocalTime(20, 0))) { app ->
                val mantra = runBlocking { app.addPractice("Tara", type = "COUNT") }
                runBlocking { app.graph.counter.add(mantra, TODAY, 3) }
                val state = DesktopState(app.reminders, app.scope, inTray = false)
                setContent { Themed { WindowContent(app.graph, app.parts, state, BackHandlers(), app.viewModels) } }
                finishOnboarding()
                open(MainScreen.STATISTICS)
                await(texts.get(Str.stats_chart_malas))
                awaitDescription("${date("yMMMMd", TODAY)}: 3 málá")

                val sat = runBlocking { app.addPractice("Shiné") }
                runBlocking { app.graph.entryWriter.addExtra(sat, TODAY.minusDays(1), minutes = 25) }
                await(texts.get(Str.stats_chart_minutes))
                val once = texts.plural(Plural.markdown_times, 1, 1)
                awaitDescription("${date("yMMMMd", TODAY.minusDays(1))}: $once")
                click(texts.get(Str.stats_chart_minutes))
                awaitDescription("${date("yMMMMd", TODAY.minusDays(1))}: ${texts.get(Str.minutes_value, 25)}")
                click(texts.get(Str.stats_view_months))
                awaitDescription("${date("yMMMM", TODAY)}: ${texts.get(Str.minutes_value, 25)}")
                click(texts.get(Str.stats_view_calendar))
                waitUntil(timeoutMillis = SCREEN_WAIT) { isGone(texts.get(Str.stats_chart_minutes)) }
            }
        }
}
