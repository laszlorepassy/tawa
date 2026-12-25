package hu.repassylaszlo.tawa.tracking

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import hu.repassylaszlo.tawa.core.ui.appLocale
import hu.repassylaszlo.tawa.core.ui.component.MenuTopBar
import hu.repassylaszlo.tawa.core.ui.component.MoreButton
import hu.repassylaszlo.tawa.core.ui.component.MoreItem
import hu.repassylaszlo.tawa.core.ui.platform.localizedDateFormat
import hu.repassylaszlo.tawa.core.ui.platform.tawaViewModel
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import java.time.LocalDate
import java.time.temporal.WeekFields

/** What the Statistics screen can show: each day, the totals of each week or month, or the days on a calendar. */
private enum class StatisticsView(val label: Str) {
    DAYS(Str.stats_view_days),
    WEEKS(Str.stats_view_weeks),
    MONTHS(Str.stats_view_months),
    CALENDAR(Str.stats_view_calendar),
}

/** The Statistics screen: what was done, by day, week or month. */
@Composable
fun StatisticsRoute(onOpenExport: () -> Unit = {}, viewModel: StatisticsViewModel = tawaViewModel()) {
    val days by viewModel.days.collectAsState()
    val today by viewModel.today.collectAsState()
    StatisticsScreen(days ?: return, today, viewModel::setMinutes, onOpenExport)
}

@Composable
fun StatisticsScreen(
    days: List<PracticeDay>,
    today: LocalDate,
    onChangeMinutes: (Long, LocalDate, Map<Long, Int>) -> Unit = { _, _, _ -> },
    onOpenExport: () -> Unit = {},
) {
    Scaffold(
        topBar = {
            MenuTopBar(stringResource(Str.menu_statistics)) {
                MoreButton(listOf(MoreItem(stringResource(Str.export_title), onClick = onOpenExport)))
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (days.isEmpty()) {
                StatisticsEmptyText(stringResource(Str.stats_empty))
            } else {
                Statistics(days, today, onChangeMinutes)
            }
        }
    }
}

@Composable
private fun Statistics(
    days: List<PracticeDay>,
    today: LocalDate,
    onChangeMinutes: (Long, LocalDate, Map<Long, Int>) -> Unit,
) {
    var view by rememberSaveable { mutableStateOf(StatisticsView.DAYS) }
    var changing by remember { mutableStateOf<Pair<LocalDate, PracticeOfDay>?>(null) }
    val onChange = { date: LocalDate, practice: PracticeOfDay -> changing = date to practice }
    changing?.let { (date, practice) ->
        DayMinutesDialog(practice, onDismiss = { changing = null }) { minutes ->
            onChangeMinutes(practice.practiceId, date, minutes)
            changing = null
        }
    }
    ViewChips(view) { view = it }
    val firstDay = WeekFields.of(appLocale()).firstDayOfWeek
    when (view) {
        StatisticsView.DAYS -> PracticeDayList(days, onChange)
        StatisticsView.WEEKS -> {
            val dates = rememberDateNames("yMMMd")
            val weeks = remember(days, firstDay) { practiceWeeks(days, firstDay) }
            PracticePeriodList(weeks) { "${dates(it.first)} – ${dates(it.last)}" }
        }
        StatisticsView.MONTHS -> {
            val dates = rememberDateNames("yMMMM")
            PracticePeriodList(remember(days) { practiceMonths(days) }) { dates(it.first) }
        }
        StatisticsView.CALENDAR -> PracticeCalendar(days, today, firstDay, onChange)
    }
}

@Composable
private fun ViewChips(chosen: StatisticsView, onChoose: (StatisticsView) -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.lg).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        StatisticsView.entries.forEach { view ->
            FilterChip(
                selected = view == chosen,
                onClick = { onChoose(view) },
                label = { Text(stringResource(view.label)) },
            )
        }
    }
}

/** Names a day, or its month, with the fields of [skeleton] in the language of the app. */
@Composable
fun rememberDateNames(skeleton: String): (LocalDate) -> String {
    val locale = appLocale()
    return remember(skeleton, locale) {
        val format = localizedDateFormat(skeleton, locale)
        return@remember { date -> format.format(date).replaceFirstChar { it.titlecase(locale) } }
    }
}

/** What the Statistics or the Mantras screen says while it has nothing to list. */
@Composable
fun StatisticsEmptyText(text: String) {
    Box(Modifier.fillMaxSize().padding(Spacing.xl), contentAlignment = Alignment.Center) {
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}
