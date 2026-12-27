package hu.repassylaszlo.tawa.tracking

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import hu.repassylaszlo.tawa.core.ui.appLocale
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.text.NameLength
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.nameOfDay
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import hu.repassylaszlo.tawa.core.ui.theme.practiceColor
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.minus
import kotlinx.datetime.minusMonth
import kotlinx.datetime.plusMonth
import kotlinx.datetime.yearMonth

private val DAY_CIRCLE = 40.dp
private val DAY_CELL = 56.dp
private val TODAY_RING = 1.dp
private val DONE_DOT = 5.dp
private const val MAX_DOTS = 3

/** How far back a forgotten practice can be added. */
private const val YEARS_BACK = 10L

/**
 * A month at a time, with the days marked on which something was done, and the colours of its practices under them. A
 * tap on one shows it below. The other days are plain; with [onAdd] they can be chosen too, up to today, to add what
 * was forgotten.
 */
@Composable
fun PracticeCalendar(
    days: List<PracticeDay>,
    today: LocalDate,
    firstDay: DayOfWeek,
    changeOf: ChangeOfDay,
    onAdd: ((LocalDate) -> Unit)? = null,
) {
    var month by rememberSaveable { mutableStateOf(today.yearMonth) }
    var chosen by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    val byDate = days.associateBy { it.date }
    val addable = onAdd?.let { today.minus(YEARS_BACK, DateTimeUnit.YEAR) }
    val earliest = listOfNotNull(days.lastOrNull()?.date, today, addable).min()
    // A day may be ahead of today if the clock was set back.
    val latest = listOfNotNull(days.firstOrNull()?.date, today).max()
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        MonthHeader(month, earliest.yearMonth..latest.yearMonth) {
            month = it
            chosen = null
        }
        WeekdayRow(firstDay)
        calendarWeeks(month, firstDay).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                week.forEach { date ->
                    Box(Modifier.weight(1f).height(DAY_CELL), contentAlignment = Alignment.TopCenter) {
                        val practices = byDate[date]?.practices.orEmpty()
                        when {
                            date == null -> Unit
                            practices.isNotEmpty() || (onAdd != null && date <= today) ->
                                ChoosableDay(date, practices, date == today, date == chosen) { chosen = date }
                            else -> DayNumber(date, Modifier.todayRing(date == today))
                        }
                    }
                }
            }
        }
        ChosenDay(chosen, byDate[chosen], changeOf, onAdd?.takeIf { chosen?.let { it <= today } == true })
    }
}

/** What was done on the chosen day, and the button that adds to it. */
@Composable
private fun ChosenDay(date: LocalDate?, day: PracticeDay?, changeOf: ChangeOfDay, onAdd: ((LocalDate) -> Unit)?) {
    when {
        date == null -> Detail(stringResource(Str.stats_calendar_hint))
        day != null -> DayCard(day) { changeOf(date, it) }
        else -> StatisticsCard(rememberDateNames("yMMMMEEEEd")(date)) { Detail(stringResource(Str.stats_day_empty)) }
    }
    if (date != null && onAdd != null) {
        OutlinedButton(onClick = { onAdd(date) }) { Text(stringResource(Str.stats_add_practice)) }
    }
}

@Composable
private fun MonthHeader(month: YearMonth, months: ClosedRange<YearMonth>, onMonth: (YearMonth) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onMonth(month.minusMonth()) }, enabled = month > months.start) {
            Icon(TawaIcons.ChevronStart, contentDescription = stringResource(Str.stats_previous_month))
        }
        Text(
            rememberDateNames("yMMMM")(month.firstDay),
            modifier = Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        IconButton(onClick = { onMonth(month.plusMonth()) }, enabled = month < months.endInclusive) {
            Icon(TawaIcons.ChevronEnd, contentDescription = stringResource(Str.stats_next_month))
        }
    }
}

@Composable
private fun WeekdayRow(firstDay: DayOfWeek) {
    val locale = appLocale()
    Row(Modifier.fillMaxWidth()) {
        DayOfWeek.entries.let { days -> days.drop(firstDay.ordinal) + days.take(firstDay.ordinal) }.forEach { day ->
            val name = nameOfDay(day, NameLength.FULL, locale)
            Text(
                nameOfDay(day, NameLength.NARROW, locale),
                modifier = Modifier.weight(1f).clearAndSetSemantics { contentDescription = name },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
    }
}

/** One with something done is a filled circle with the dots of its [practices]; it is darker while it is shown. */
@Composable
private fun ChoosableDay(
    date: LocalDate,
    practices: List<PracticeOfDay>,
    isToday: Boolean,
    isChosen: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val name = rememberDateNames("yMMMMEEEEd")(date)
    val (ground, ink) = when {
        isChosen -> colors.primary to colors.onPrimary
        practices.isNotEmpty() -> colors.primaryContainer to colors.onPrimaryContainer
        else -> Color.Transparent to colors.onSurfaceVariant
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        DayNumber(
            date,
            modifier = Modifier
                .clip(CircleShape)
                .background(ground)
                .todayRing(isToday)
                .selectable(selected = isChosen, role = Role.Button, onClick = onClick)
                .semantics { contentDescription = name },
            color = ink,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            practices.take(MAX_DOTS).forEach {
                Box(Modifier.size(DONE_DOT).background(practiceColor(it.colorArgb), CircleShape))
            }
        }
    }
}

@Composable
private fun DayNumber(
    date: LocalDate,
    modifier: Modifier,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Box(modifier.size(DAY_CIRCLE), contentAlignment = Alignment.Center) {
        Text(date.day.toString(), color = color, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
    }
}

@Composable
private fun Modifier.todayRing(isToday: Boolean): Modifier =
    if (isToday) border(TODAY_RING, MaterialTheme.colorScheme.outline, CircleShape) else this
