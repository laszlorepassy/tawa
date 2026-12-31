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
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import hu.repassylaszlo.tawa.core.ui.theme.practiceColor
import hu.repassylaszlo.tawa.domain.minusDays
import hu.repassylaszlo.tawa.domain.model.PracticeType
import hu.repassylaszlo.tawa.domain.startOfWeek
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.yearMonth

private val BAR_MAX_HEIGHT = 80.dp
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

/** The minutes sat, the malas said and the times something was done to the end, from [first] on. */
data class ChartBar(val first: LocalDate, val minutes: Int, val malas: Int, val times: Int = 0)

/** What the bars of a practice count. */
private enum class ChartMeasure(val label: Str, val amount: (ChartBar) -> Int) {
    MINUTES(Str.stats_chart_minutes, ChartBar::minutes),
    MALAS(Str.stats_chart_malas, ChartBar::malas),
    TIMES(Str.stats_chart_times, ChartBar::times),
}

/** Whether the chart of a timed practice was asked for its minutes, and how it is asked. */
data class MinutesChoice(val isChosen: Boolean = false, val onChoose: (Boolean) -> Unit = {})

/** The steps of the bars up to [today]; a week begins on [firstDay]. */
data class ChartRange(val step: ChartStep, val today: LocalDate, val firstDay: DayOfWeek)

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
            ChartStep.WEEK -> it.startOfWeek(firstDay)
            ChartStep.MONTH -> it.yearMonth.firstDay
        }
    }
    val done = days.groupBy({ start(it.date) }, { it.practices })
    return (count - 1L downTo 0L).map { back ->
        val first = when (step) {
            ChartStep.DAY -> today.minusDays(back)
            ChartStep.WEEK -> start(today).minusDays(back * DAYS_IN_WEEK)
            ChartStep.MONTH -> start(today).minus(back, DateTimeUnit.MONTH)
        }
        val practices = done[first].orEmpty().flatten()
        ChartBar(
            first = first,
            minutes = practices.sumOf { it.minutes ?: 0 },
            malas = practices.sumOf { it.malas },
            times = practices.sumOf { it.completed },
        )
    }
}

/**
 * What can be counted, the one shown at first ahead. A timed practice has its sittings, as that one sat down counts for
 * more than for how long, and its minutes, unless its time was never measured, as in the records of former versions.
 */
private fun measuresOf(practice: PracticeOfDay, days: List<PracticeDay>): List<ChartMeasure> = when (practice.type) {
    PracticeType.COUNT -> listOf(ChartMeasure.MALAS)
    PracticeType.UNTIMED -> listOf(ChartMeasure.TIMES)
    PracticeType.TIMED -> {
        val isMeasured = days.any { day -> day.practices.any { it.minutes != null } }
        listOfNotNull(ChartMeasure.TIMES, ChartMeasure.MINUTES.takeIf { isMeasured })
    }
}

/**
 * One [practice] in the last days, weeks or months as bars, as many as there is room for, in its malas, times or
 * minutes, as [inMinutes] says. [onOpenMalas] leads to the malas of each day, where there are any.
 */
@Composable
fun PracticeChart(
    practice: PracticeOfDay,
    days: List<PracticeDay>,
    range: ChartRange,
    inMinutes: MinutesChoice = MinutesChoice(),
    onOpenMalas: (() -> Unit)? = null,
) {
    val own = remember(practice.practiceId, days) { days.onlyOf(setOf(practice.practiceId)) }
    val measures = measuresOf(practice, own)
    val measure = ChartMeasure.MINUTES.takeIf { inMinutes.isChosen && it in measures } ?: measures.first()
    StatisticsCard(practice.name) {
        if (measures.size > 1) {
            MeasureChips(measures, measure) { inMinutes.onChoose(it == ChartMeasure.MINUTES) }
        } else {
            Text(
                stringResource(measure.label),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val place = range.step.place * LocalDensity.current.fontScale
            val count = (maxWidth / place).toInt().coerceIn(MIN_BARS, range.step.most)
            val bars = chartBars(own, range.step, range.today, range.firstDay, count)
            if (bars.all { measure.amount(it) == 0 }) {
                Text(
                    stringResource(Str.stats_chart_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Bars(bars, measure, range.step, practiceColor(practice.colorArgb))
            }
        }
        onOpenMalas?.let { TextButton(onClick = it) { Text(stringResource(Str.mantras_days)) } }
    }
}

@Composable
private fun MeasureChips(measures: List<ChartMeasure>, chosen: ChartMeasure, onChoose: (ChartMeasure) -> Unit) {
    Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        measures.forEach { measure ->
            FilterChip(
                selected = measure == chosen,
                onClick = { onChoose(measure) },
                label = { Text(stringResource(measure.label)) },
            )
        }
    }
}

@Composable
private fun Bars(bars: List<ChartBar>, measure: ChartMeasure, step: ChartStep, color: Color) {
    val spoken = spokenBars(bars, measure, step)
    val names = rememberDateNames(
        when (step) {
            ChartStep.DAY -> "d"
            ChartStep.WEEK -> "MMMd"
            ChartStep.MONTH -> "MMM"
        },
    )
    val weekdays = rememberDateNames("EEEEE")
    val most = bars.maxOf(measure.amount)
    Row(
        modifier = Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalAlignment = Alignment.Bottom,
    ) {
        bars.forEach { bar ->
            val start = bar.first
            val amount = measure.amount(bar)
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                if (amount > 0) ChartText(amount.toString())
                Box(
                    Modifier
                        .widthIn(max = BAR_MAX_WIDTH)
                        .fillMaxWidth()
                        .height((BAR_MAX_HEIGHT * amount / most).coerceAtLeast(BAR_MIN_HEIGHT))
                        .background(
                            if (amount > 0) color else MaterialTheme.colorScheme.surfaceContainerHighest,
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
private fun spokenBars(bars: List<ChartBar>, measure: ChartMeasure, step: ChartStep): String {
    val names = rememberDateNames(if (step == ChartStep.MONTH) "yMMMM" else "yMMMMd")
    return bars.filter { measure.amount(it) > 0 }.map { bar ->
        val amount = measure.amount(bar)
        val done = when (measure) {
            ChartMeasure.MINUTES -> stringResource(Str.minutes_value, amount)
            ChartMeasure.MALAS -> pluralStringResource(Plural.markdown_malas, amount, amount)
            ChartMeasure.TIMES -> pluralStringResource(Plural.markdown_times, amount, amount)
        }
        "${names(bar.first)}: $done"
    }.joinToString("; ")
}
