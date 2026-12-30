package hu.repassylaszlo.tawa.practice

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import hu.repassylaszlo.tawa.core.ui.FirstRunGateViewModel
import hu.repassylaszlo.tawa.core.ui.component.CARDS_MAX_WIDTH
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
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import hu.repassylaszlo.tawa.domain.minusDays
import hu.repassylaszlo.tawa.domain.model.MIN_DAILY_GOAL
import hu.repassylaszlo.tawa.domain.model.Practice
import hu.repassylaszlo.tawa.domain.model.PracticeType
import hu.repassylaszlo.tawa.domain.model.ReminderSlot
import hu.repassylaszlo.tawa.reminding.SignalSettings
import hu.repassylaszlo.tawa.reminding.SittingViewModel
import hu.repassylaszlo.tawa.reminding.TimerSetupCard
import hu.repassylaszlo.tawa.reminding.setupKey
import hu.repassylaszlo.tawa.tracking.ChangeMalasDialog
import hu.repassylaszlo.tawa.tracking.CounterHelp
import hu.repassylaszlo.tawa.tracking.ExactAlarmNotice
import hu.repassylaszlo.tawa.tracking.FinishedNoteDialog
import hu.repassylaszlo.tawa.tracking.MalaRecordsCard
import hu.repassylaszlo.tawa.tracking.MantraCounterCard
import hu.repassylaszlo.tawa.tracking.MantraCounterScreen
import hu.repassylaszlo.tawa.tracking.MantraStats
import hu.repassylaszlo.tawa.tracking.MantraTodayCard
import hu.repassylaszlo.tawa.tracking.MantrasViewModel
import hu.repassylaszlo.tawa.tracking.PracticesTodayViewModel
import hu.repassylaszlo.tawa.tracking.StatisticsViewModel
import hu.repassylaszlo.tawa.tracking.malaGoal
import hu.repassylaszlo.tawa.tracking.mantraSummary

private const val DAYS_OF_WEEK = 7L

/** The ways out of the page of a practice. */
class PracticePageExits(val onBack: () -> Unit, val onEdit: () -> Unit)

/** What covers the page of a practice, or asks something over it. */
private enum class PageLayer { COUNTER, CHANGE_MALAS }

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
    val item = state.active.find { it.practice.id == practiceId }
    if (item == null) {
        LeaveIfGone(practiceId, state, viewModel, exits.onBack)
        return
    }
    val practice = item.practice
    val mantra = mantras?.find { it.practiceId == practiceId }
    var layer by rememberSaveable(practiceId) { mutableStateOf<PageLayer?>(null) }
    val close = { layer = null }
    BackHandler(onBack = exits.onBack)
    if (layer == PageLayer.COUNTER && mantra != null) {
        CounterLayer(mantra, practice.malaGoal, onCount = { mantrasViewModel.count(practiceId) }, onBack = close)
        return
    }
    if (layer == PageLayer.CHANGE_MALAS && mantra != null) {
        ChangeMalasDialog(mantra, onDismiss = close, onConfirm = { date, malas ->
            mantrasViewModel.setDay(practiceId, date, malas)
            close()
        })
    }
    Scaffold(
        topBar = { PracticeTopBar(practice, exits) },
        // At the foot of the screen, apart from the keeping of the malas.
        bottomBar = { mantra?.let { CounterBar(it) { layer = PageLayer.COUNTER } } },
    ) { padding ->
        CardPage(Modifier.padding(padding)) {
            practice.notes?.let { DescriptionText(it) }
            when (practice.practiceType) {
                PracticeType.TIMED -> TimedCards(practice, sittings, signal)
                PracticeType.UNTIMED -> UntimedCard(practiceId)
                PracticeType.COUNT -> if (mantra != null) {
                    MantraTodayCard(
                        onAddMala = { mantrasViewModel.addMala(practiceId) },
                        onChangeMalas = { layer = PageLayer.CHANGE_MALAS },
                    )
                }
            }
            FactsCard(practiceFacts(practice, mantra, item.slots))
            if (mantra != null) MalaRecordsCard(practiceId, mantrasViewModel)
        }
    }
}

/** The way to the counter, where the thumb is. */
@Composable
private fun CounterBar(mantra: MantraStats, onOpen: () -> Unit) = Box(
    Modifier
        .fillMaxWidth()
        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
        .padding(Spacing.lg),
    contentAlignment = Alignment.Center,
) {
    MantraCounterCard(mantra, onOpen)
}

/** The counter, the first time with its help open. */
@Composable
private fun CounterLayer(
    mantra: MantraStats,
    dailyGoal: Int?,
    onCount: () -> Unit,
    onBack: () -> Unit,
    gate: FirstRunGateViewModel = tawaViewModel(),
) {
    val hintSeen by gate.counterHintSeen.collectAsState()
    var isAsked by rememberSaveable { mutableStateOf(false) }
    val isOpen = isAsked || !hintSeen
    val help = CounterHelp(isOpen, onToggle = {
        isAsked = !isOpen
        if (isOpen) gate.hideCounterHint()
    })
    MantraCounterScreen(mantra, onCount, onBack, help, dailyGoal)
}

@Composable
private fun DescriptionText(text: String) = Text(
    text,
    modifier = Modifier.widthIn(max = CARDS_MAX_WIDTH).fillMaxWidth(),
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)

@Composable
private fun PracticeTopBar(practice: Practice, exits: PracticePageExits) = ScreenTopBar(
    title = { Text(practice.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
    navigationIcon = TawaIcons.ChevronStart,
    navigationLabel = stringResource(Str.action_back),
    onNavigate = exits.onBack,
    actions = { MoreButton(listOf(MoreItem(stringResource(Str.practice_edit), onClick = exits.onEdit))) },
)

@Composable
private fun TimedCards(practice: Practice, sittings: SittingViewModel, signal: SignalSettings) {
    ExactAlarmNotice()
    TimerSetupCard(
        setupKey = practice.setupKey,
        minutes = practice.timerMinutes,
        signal = signal,
        onMinutes = { sittings.choose(practice, it) },
        onBegin = { sittings.start(practice.id) },
    )
}

@Composable
private fun UntimedCard(practiceId: Long, viewModel: PracticesTodayViewModel = tawaViewModel()) {
    val rows by viewModel.rows.collectAsState()
    rows[practiceId]?.let { DoneTodayCard(it, viewModel::finish, viewModel::takeBack) }
    FinishedNoteDialog(viewModel)
}

/** Today, the total of a mantra or the last week of the others, and the reminder times. A sentence has no label. */
@Composable
private fun practiceFacts(
    practice: Practice,
    mantra: MantraStats?,
    slots: List<ReminderSlot>,
    viewModel: PracticesTodayViewModel = tawaViewModel(),
): List<Pair<String?, String>> {
    val rows by viewModel.rows.collectAsState()
    return buildList {
        rows[practice.id]?.week?.let { add(null to stringResource(Str.week_progress, it.done, it.target)) }
        if (mantra == null) {
            if (practice.practiceType == PracticeType.TIMED) {
                add(null to sittingsTodaySentence(practice))
            }
            if (practice.practiceType != PracticeType.COUNT) {
                add(stringResource(Str.practice_week) to weekText(practice.id))
            }
        } else {
            add(null to mantraSummary(mantra, practice.malaGoal))
        }
        val timeFormat = rememberTimeOfDayFormat()
        val times = slots.enabledTimes().sorted().joinToString(transform = timeFormat::format)
        add(stringResource(Str.menu_reminders) to times.ifEmpty { stringResource(Str.practice_no_reminder) })
    }
}

/** What there is of the sittings of today against the daily goal, in a sentence. */
@Composable
private fun sittingsTodaySentence(practice: Practice, viewModel: PracticesTodayViewModel = tawaViewModel()): String {
    val rows by viewModel.rows.collectAsState()
    val done = rows[practice.id]?.done ?: 0
    val goal = practice.goal.target
    return when {
        goal <= MIN_DAILY_GOAL && done == 0 -> stringResource(Str.sittings_today_none)
        goal <= MIN_DAILY_GOAL -> pluralStringResource(Plural.sittings_today, done, done)
        done == 0 -> stringResource(Str.sittings_today_none_of_goal, goal)
        done < goal -> stringResource(Str.sittings_today_of_goal, done, goal)
        done == goal -> stringResource(Str.sittings_today_goal, goal)
        else -> stringResource(Str.sittings_today_over_goal, done, goal)
    }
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
