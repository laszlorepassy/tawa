package hu.repassylaszlo.tawa.practice

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import hu.repassylaszlo.tawa.core.ui.component.CardPage
import hu.repassylaszlo.tawa.core.ui.component.FactsCard
import hu.repassylaszlo.tawa.core.ui.component.MoreButton
import hu.repassylaszlo.tawa.core.ui.component.MoreItem
import hu.repassylaszlo.tawa.core.ui.component.ScreenTopBar
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.platform.BackHandler
import hu.repassylaszlo.tawa.core.ui.platform.tawaViewModel
import hu.repassylaszlo.tawa.core.ui.rememberTimeOfDayFormat
import hu.repassylaszlo.tawa.core.ui.text.Plural
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.pluralStringResource
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.domain.model.Practice
import hu.repassylaszlo.tawa.domain.model.PracticeType
import hu.repassylaszlo.tawa.domain.model.ReminderSlot
import hu.repassylaszlo.tawa.reminding.SignalSettings
import hu.repassylaszlo.tawa.reminding.SittingViewModel
import hu.repassylaszlo.tawa.reminding.TimerSetupCard
import hu.repassylaszlo.tawa.tracking.ChangeMalasDialog
import hu.repassylaszlo.tawa.tracking.ExactAlarmNotice
import hu.repassylaszlo.tawa.tracking.MantraCounterCard
import hu.repassylaszlo.tawa.tracking.MantraCounterScreen
import hu.repassylaszlo.tawa.tracking.MantraDaysScreen
import hu.repassylaszlo.tawa.tracking.MantraStats
import hu.repassylaszlo.tawa.tracking.MantraTodayCard
import hu.repassylaszlo.tawa.tracking.MantrasViewModel
import hu.repassylaszlo.tawa.tracking.PracticesTodayViewModel
import hu.repassylaszlo.tawa.tracking.StatisticsViewModel
import hu.repassylaszlo.tawa.tracking.malaGoal
import hu.repassylaszlo.tawa.tracking.malasText
import hu.repassylaszlo.tawa.tracking.mantrasOfGoalText

private const val DAYS_OF_WEEK = 7L

/** The ways out of the page of a practice. */
class PracticePageExits(val onBack: () -> Unit, val onEdit: () -> Unit, val onTimerSettings: () -> Unit)

/** What covers the page of a practice, or asks something over it. */
private enum class PageLayer { COUNTER, DAYS, CHANGE_MALAS, DELETE }

/** The page of one practice: what is done with it on top, and under that what there has been of it. */
@Suppress("LongParameterList")
@Composable
fun PracticePageRoute(
    practiceId: Long,
    sittings: SittingViewModel,
    signal: SignalSettings,
    exits: PracticePageExits,
    viewModel: PracticeListViewModel = tawaViewModel(),
    mantrasViewModel: MantrasViewModel = tawaViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val mantras by mantrasViewModel.mantras.collectAsState()
    val item = state.items.find { it.practice.id == practiceId }
    // Archived or deleted, here or on another device.
    if (item == null) {
        if (state.isLoaded) LaunchedEffect(practiceId) { exits.onBack() }
        return
    }
    val practice = item.practice
    val mantra = mantras?.find { it.practiceId == practiceId }
    var layer by rememberSaveable(practiceId) { mutableStateOf<PageLayer?>(null) }
    val close = { layer = null }
    BackHandler(onBack = exits.onBack)
    if (mantra != null && (layer == PageLayer.COUNTER || layer == PageLayer.DAYS)) {
        MantraLayer(mantra, layer == PageLayer.DAYS, mantrasViewModel, onLayer = { layer = it })
        return
    }
    if (layer == PageLayer.CHANGE_MALAS && mantra != null) {
        ChangeMalasDialog(mantra, onDismiss = close, onConfirm = { date, malas ->
            mantrasViewModel.setDay(practiceId, date, malas)
            close()
        })
    }
    if (layer == PageLayer.DELETE) {
        DeleteDialog(practice, mantra, state.entryCounts[practiceId] ?: 0, close) { viewModel.delete(practiceId) }
    }
    Scaffold(
        topBar = {
            PracticeTopBar(practice, exits, onLayer = { layer = it }) { viewModel.setArchived(practiceId, true) }
        },
    ) { padding ->
        CardPage(Modifier.padding(padding)) {
            when (practice.practiceType) {
                PracticeType.TIMED -> TimedCards(practice, sittings, signal)
                PracticeType.UNTIMED -> UntimedCard(practiceId)
                PracticeType.COUNT -> mantra?.let {
                    MantraTodayCard(
                        mantra = it,
                        goal = practice.malaGoal,
                        onAddMala = { mantrasViewModel.addMala(practiceId) },
                        onSetToday = { malas -> mantrasViewModel.setDay(practiceId, it.lastDay, malas) },
                    )
                    MantraCounterCard(it) { layer = PageLayer.COUNTER }
                }
            }
            FactsCard(practiceFacts(practice, mantra, item.slots))
        }
    }
}

@Composable
private fun DeleteDialog(
    practice: Practice,
    mantra: MantraStats?,
    entries: Int,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) = DeletePracticeDialog(
    practiceName = practice.name,
    body = mantra?.let { stringResource(Str.mantras_delete_body, malasText(it.total)) }
        ?: pluralStringResource(Plural.practice_delete_dialog_body, entries, entries),
    onConfirm = onConfirm,
    onDismiss = onDismiss,
)

/** The counter of the mantra over the page, or its [days] over that. */
@Composable
private fun MantraLayer(
    mantra: MantraStats,
    days: Boolean,
    viewModel: MantrasViewModel,
    onLayer: (PageLayer?) -> Unit,
) {
    // The days are opened from the counter and from the page.
    var fromCounter by rememberSaveable { mutableStateOf(false) }
    val id = mantra.practiceId
    if (days) {
        MantraDaysScreen(
            mantra = mantra,
            onSetDay = { date, malas -> viewModel.setDay(id, date, malas) },
            onBack = { onLayer(PageLayer.COUNTER.takeIf { fromCounter }) },
        )
    } else {
        MantraCounterScreen(
            mantra = mantra,
            onCount = { viewModel.count(id) },
            onStepBack = { viewModel.stepBack(id) },
            onOpenDays = {
                fromCounter = true
                onLayer(PageLayer.DAYS)
            },
            onBack = { onLayer(null) },
        )
    }
}

@Composable
private fun PracticeTopBar(
    practice: Practice,
    exits: PracticePageExits,
    onLayer: (PageLayer) -> Unit,
    onArchive: () -> Unit,
) = ScreenTopBar(
    title = { Text(practice.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
    navigationIcon = TawaIcons.ChevronStart,
    navigationLabel = stringResource(Str.action_back),
    onNavigate = exits.onBack,
    actions = {
        val ofType = when (practice.practiceType) {
            PracticeType.TIMED ->
                listOf(MoreItem(stringResource(Str.sitting_settings), onClick = exits.onTimerSettings))

            PracticeType.COUNT -> listOf(
                MoreItem(stringResource(Str.mantras_change)) { onLayer(PageLayer.CHANGE_MALAS) },
                MoreItem(stringResource(Str.mantras_days)) { onLayer(PageLayer.DAYS) },
            )

            PracticeType.UNTIMED -> emptyList()
        }
        MoreButton(
            listOf(MoreItem(stringResource(Str.practice_edit), onClick = exits.onEdit)) + ofType + listOf(
                MoreItem(stringResource(Str.practice_list_archive), onClick = onArchive),
                MoreItem(stringResource(Str.practice_list_delete), isDestructive = true) { onLayer(PageLayer.DELETE) },
            ),
        )
    },
)

@Composable
private fun TimedCards(practice: Practice, sittings: SittingViewModel, signal: SignalSettings) {
    val lengths by sittings.lengths.collectAsState()
    ExactAlarmNotice()
    TimerSetupCard(
        practice = practice,
        minutes = lengths[practice.id] ?: practice.timerMinutes,
        signal = signal,
        onMinutes = { sittings.choose(practice, it) },
        onBegin = { sittings.start(practice.id) },
    )
}

@Composable
private fun UntimedCard(practiceId: Long, viewModel: PracticesTodayViewModel = tawaViewModel()) {
    val rows by viewModel.rows.collectAsState()
    rows[practiceId]?.let { DoneTodayCard(it, viewModel::finish, viewModel::takeBack) }
}

/** The total, the last week and the reminder times, each with its label. */
@Composable
private fun practiceFacts(practice: Practice, mantra: MantraStats?, slots: List<ReminderSlot>) = buildList {
    if (mantra == null) {
        if (practice.practiceType != PracticeType.COUNT) add(stringResource(Str.practice_week) to weekText(practice.id))
    } else {
        val total = mantra.mantraGoal?.let { mantrasOfGoalText(mantra.mantras, it) } ?: malasText(mantra.total)
        add(stringResource(Str.practice_total) to total)
        add(stringResource(Str.practice_week) to malasText(mantra.week))
    }
    val timeFormat = rememberTimeOfDayFormat()
    val times = slots.filter { it.enabled }.map { it.minuteOfDay }.sorted().joinToString(transform = timeFormat::format)
    add(stringResource(Str.menu_reminders) to times.ifEmpty { stringResource(Str.practice_no_reminder) })
}

/** "5 times · 150 min", or without a known length "5 times". */
@Composable
private fun weekText(practiceId: Long, statistics: StatisticsViewModel = tawaViewModel()): String {
    val days by statistics.days.collectAsState()
    val today by statistics.today.collectAsState()
    val week = days.orEmpty().filter { it.date > today.minusDays(DAYS_OF_WEEK) }
        .flatMap { day -> day.practices.filter { it.practiceId == practiceId } }
    val done = week.sumOf { it.completed }
    val times = pluralStringResource(Plural.practice_times, done, done)
    val minutes = week.mapNotNull { it.minutes }.sum()
    return if (minutes == 0) times else "$times · ${stringResource(Str.minutes_value, minutes)}"
}
