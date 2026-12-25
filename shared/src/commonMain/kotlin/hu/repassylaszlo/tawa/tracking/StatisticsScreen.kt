package hu.repassylaszlo.tawa.tracking

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import hu.repassylaszlo.tawa.core.ui.appLocale
import hu.repassylaszlo.tawa.core.ui.component.MenuTopBar
import hu.repassylaszlo.tawa.core.ui.component.PracticeDot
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

/** The Statistics screen: what was done, by day, week or month. The daily malas of a mantra open over it. */
@Composable
fun StatisticsRoute(
    viewModel: StatisticsViewModel = tawaViewModel(),
    mantrasViewModel: MantrasViewModel = tawaViewModel(),
) {
    val days by viewModel.days.collectAsState()
    val today by viewModel.today.collectAsState()
    val mantras by mantrasViewModel.mantras.collectAsState()
    var openMantra by rememberSaveable { mutableStateOf<Long?>(null) }
    val mantra = mantras?.find { it.practiceId == openMantra }
    // Keeps what was chosen while the daily malas are open.
    val kept = rememberSaveableStateHolder()
    if (mantra != null) {
        MantraDaysScreen(
            mantra = mantra,
            onSetDay = { date, malas -> mantrasViewModel.setDay(mantra.practiceId, date, malas) },
            onBack = { openMantra = null },
        )
        return
    }
    val shown = days ?: return
    kept.SaveableStateProvider(Unit) {
        StatisticsScreen(
            days = shown,
            today = today,
            onChangeMinutes = viewModel::setMinutes,
            mantraIds = mantras.orEmpty().map { it.practiceId }.toSet(),
            onOpenMalas = { openMantra = it },
        )
    }
}

/** [mantraIds] are the practices whose daily malas can be opened. */
@Composable
fun StatisticsScreen(
    days: List<PracticeDay>,
    today: LocalDate,
    onChangeMinutes: (Long, LocalDate, Map<Long, Int>) -> Unit = { _, _, _ -> },
    mantraIds: Set<Long> = emptySet(),
    onOpenMalas: (Long) -> Unit = {},
) {
    Scaffold(
        topBar = {
            MenuTopBar(stringResource(Str.menu_statistics))
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (days.isEmpty()) {
                StatisticsEmptyText(stringResource(Str.stats_empty))
            } else {
                Statistics(days, today, onChangeMinutes) { id -> { onOpenMalas(id) }.takeIf { id in mantraIds } }
            }
        }
    }
}

@Composable
private fun Statistics(
    days: List<PracticeDay>,
    today: LocalDate,
    onChangeMinutes: (Long, LocalDate, Map<Long, Int>) -> Unit,
    malasOf: (Long) -> (() -> Unit)?,
) {
    var view by rememberSaveable { mutableStateOf(StatisticsView.DAYS) }
    // Empty while all of them are shown.
    var chosenIds by rememberSaveable { mutableStateOf(emptyList<Long>()) }
    var changing by remember { mutableStateOf<Pair<LocalDate, PracticeOfDay>?>(null) }
    changing?.let { (date, practice) ->
        DayMinutesDialog(practice, onDismiss = { changing = null }) { minutes ->
            onChangeMinutes(practice.practiceId, date, minutes)
            changing = null
        }
    }
    val practices = remember(days) { days.practices() }
    // One that was chosen may have been deleted since.
    val chosen = practices.filter { it.practiceId in chosenIds }
    val shown = chosen.ifEmpty { practices }
    val shownDays = remember(days, shown) { days.onlyOf(shown.map { it.practiceId }.toSet()) }
    ViewChips(view) { view = it }
    if (practices.size > 1) {
        PracticeChips(practices, chosen.map { it.practiceId }) { chosenIds = it }
    }
    StatisticsContent(view, shownDays, today, onChange = { date, practice -> changing = date to practice }) { range ->
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            shown.forEach { PracticeChart(it, shownDays, range, malasOf(it.practiceId)) }
        }
    }
}

@Composable
private fun StatisticsContent(
    view: StatisticsView,
    days: List<PracticeDay>,
    today: LocalDate,
    onChange: (LocalDate, PracticeOfDay) -> Unit,
    charts: @Composable (ChartRange) -> Unit,
) {
    val firstDay = WeekFields.of(appLocale()).firstDayOfWeek
    when (view) {
        StatisticsView.DAYS -> PracticeDayList(days, onChange) { charts(ChartRange(ChartStep.DAY, today, firstDay)) }
        StatisticsView.WEEKS -> {
            val dates = rememberDateNames("yMMMd")
            val weeks = remember(days, firstDay) { practiceWeeks(days, firstDay) }
            PracticePeriodList(weeks, chart = { charts(ChartRange(ChartStep.WEEK, today, firstDay)) }) {
                "${dates(it.first)} – ${dates(it.last)}"
            }
        }
        StatisticsView.MONTHS -> {
            val dates = rememberDateNames("yMMMM")
            val months = remember(days) { practiceMonths(days) }
            PracticePeriodList(months, chart = { charts(ChartRange(ChartStep.MONTH, today, firstDay)) }) {
                dates(it.first)
            }
        }
        StatisticsView.CALENDAR -> PracticeCalendar(days, today, firstDay, onChange)
    }
}

/** All of the practices, or the [chosen] ones. */
@Composable
private fun PracticeChips(practices: List<PracticeOfDay>, chosen: List<Long>, onChoose: (List<Long>) -> Unit) {
    // In one row, so that many practices leave room for what is below.
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = Spacing.lg),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        FilterChip(
            selected = chosen.isEmpty(),
            onClick = { onChoose(emptyList()) },
            label = { Text(stringResource(Str.stats_all_practices)) },
        )
        practices.forEach { practice ->
            val id = practice.practiceId
            FilterChip(
                selected = id in chosen,
                onClick = { onChoose(if (id in chosen) chosen - id else chosen + id) },
                label = { Text(practice.name) },
                leadingIcon = { PracticeDot(practice.colorArgb) },
            )
        }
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
