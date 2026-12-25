package hu.repassylaszlo.tawa.tracking

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import hu.repassylaszlo.tawa.core.ui.text.Plural
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.pluralStringResource
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

private val BAR_MAX_HEIGHT = 120.dp
private val BAR_MIN_HEIGHT = 2.dp
private val BAR_MAX_WIDTH = 36.dp
private val BAR_SHAPE = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)
private const val MIN_BARS = 3
private const val DAYS_IN_WEEK = 7

/** What one bar stands for. [place] is the room a bar needs with its label, and [most] is how many are of use. */
enum class ChartStep(val place: Dp, val most: Int) {
    DAY(place = 36.dp, most = 21),
    WEEK(place = 56.dp, most = 13),
    MONTH(place = 48.dp, most = 12),
}

/** The minutes sat, and the malas said, from [first] on. */
data class ChartBar(val first: LocalDate, val minutes: Int, val malas: Int)

/** The last [count] days, weeks or months up to [today], oldest first, the ones without practice too. */
fun chartBars(
    days: List<PracticeDay>,
    step: ChartStep,
    today: LocalDate,
    firstDay: DayOfWeek,
    count: Int,
): List<ChartBar> {
    val start: (LocalDate) -> LocalDate = {
        when (step) {
            ChartStep.DAY -> it
            ChartStep.WEEK -> it.with(TemporalAdjusters.previousOrSame(firstDay))
            ChartStep.MONTH -> it.withDayOfMonth(1)
        }
    }
    val done = days.groupBy({ start(it.date) }, { it.practices })
    return (count - 1L downTo 0L).map { back ->
        val first = when (step) {
            ChartStep.DAY -> today.minusDays(back)
            ChartStep.WEEK -> start(today).minusDays(back * DAYS_IN_WEEK)
            ChartStep.MONTH -> start(today).minusMonths(back)
        }
        val practices = done[first].orEmpty().flatten()
        ChartBar(first, practices.sumOf { it.minutes ?: 0 }, practices.sumOf { it.malas })
    }
}

/**
 * The practice of the last days, weeks or months as bars, as many as there is room for. They are minutes; only for an
 * owner who never measured any are they malas.
 */
@Composable
fun PracticeChart(days: List<PracticeDay>, step: ChartStep, today: LocalDate, firstDay: DayOfWeek) {
    val isMalas = days.all { day -> day.practices.all { it.minutes == null } } &&
        days.any { day -> day.practices.any { it.malas > 0 } }
    val title = stringResource(if (isMalas) Str.stats_chart_malas else Str.stats_chart_minutes)
    StatisticsCard(title) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val count = (maxWidth / (step.place * LocalDensity.current.fontScale)).toInt().coerceIn(MIN_BARS, step.most)
            val bars = chartBars(days, step, today, firstDay, count)
            val amounts = bars.map { if (isMalas) it.malas else it.minutes }
            if (amounts.all { it == 0 }) {
                Text(
                    stringResource(Str.stats_chart_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Bars(bars.map { it.first }, amounts, step, spokenBars(bars, amounts, step, isMalas))
            }
        }
    }
}

@Composable
private fun Bars(starts: List<LocalDate>, amounts: List<Int>, step: ChartStep, spoken: String) {
    val names = rememberDateNames(
        when (step) {
            ChartStep.DAY -> "d"
            ChartStep.WEEK -> "MMMd"
            ChartStep.MONTH -> "MMM"
        },
    )
    val weekdays = rememberDateNames("EEEEE")
    val most = amounts.max()
    Row(
        modifier = Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalAlignment = Alignment.Bottom,
    ) {
        starts.zip(amounts).forEach { (start, amount) ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                if (amount > 0) ChartText(amount.toString())
                Box(
                    Modifier
                        .widthIn(max = BAR_MAX_WIDTH)
                        .fillMaxWidth()
                        .height((BAR_MAX_HEIGHT * amount / most).coerceAtLeast(BAR_MIN_HEIGHT))
                        .background(
                            with(MaterialTheme.colorScheme) { if (amount > 0) primary else surfaceContainerHighest },
                            BAR_SHAPE,
                        ),
                )
                ChartText(names(start))
                if (step == ChartStep.DAY) ChartText(weekdays(start))
            }
        }
    }
}

@Composable
private fun ChartText(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        softWrap = false,
    )
}

/** What the bars show, for who cannot see them: those with something done. */
@Composable
private fun spokenBars(bars: List<ChartBar>, amounts: List<Int>, step: ChartStep, isMalas: Boolean): String {
    val names = rememberDateNames(if (step == ChartStep.MONTH) "yMMMM" else "yMMMMd")
    return bars.zip(amounts).filter { it.second > 0 }.map { (bar, amount) ->
        val done = if (isMalas) {
            pluralStringResource(Plural.markdown_malas, amount, amount)
        } else {
            stringResource(Str.minutes_value, amount)
        }
        "${names(bar.first)}: $done"
    }.joinToString("; ")
}
