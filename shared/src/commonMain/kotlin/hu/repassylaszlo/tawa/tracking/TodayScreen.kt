package hu.repassylaszlo.tawa.tracking

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import hu.repassylaszlo.tawa.core.ui.LocalNotice
import hu.repassylaszlo.tawa.core.ui.component.PracticeRowGap
import hu.repassylaszlo.tawa.core.ui.platform.tawaViewModel
import hu.repassylaszlo.tawa.core.ui.rememberTimeOfDayFormat
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import hu.repassylaszlo.tawa.domain.model.EntryStatus
import hu.repassylaszlo.tawa.domain.model.PracticeType
import kotlinx.datetime.LocalDate

@Composable
@Suppress("LongParameterList")
fun TodayRoute(
    reminders: ReminderControls? = null,
    onOpenPractice: (Long) -> Unit = {},
    onAddReminder: (Long?) -> Unit = {},
    viewModel: TodayViewModel = tawaViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshExactAlarmPermission()
                viewModel.refreshNotificationPermission()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(lifecycleOwner, viewModel) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) { viewModel.followTheClock() }
    }
    var choosesPractice by rememberSaveable { mutableStateOf(false) }
    if (choosesPractice) ReminderPracticeDialog(onAddReminder, onDismiss = { choosesPractice = false })
    TodayScreen(
        state = state,
        onToggleExpanded = viewModel::toggleExpanded,
        onAnswer = viewModel::answer,
        onClearAnswer = viewModel::clearAnswer,
        onNotificationPermissionRequested = viewModel::recordNotificationPermissionRequested,
        onPreviousDay = viewModel::showPreviousDay,
        onNextDay = viewModel::showNextDay,
        onToday = { viewModel.showToday() },
        onNote = viewModel.keepNote,
        reminders = reminders,
        onOpenPractice = onOpenPractice,
        onAddReminder = { choosesPractice = true },
        onStartSitting = viewModel::startSitting,
    )
}

@Composable
private fun TodayTopBar(
    state: TodayUiState,
    actions: TodayHeaderActions,
    reminders: ReminderControls?,
    onAddReminder: () -> Unit,
) {
    Column {
        TodayHeader(state.date, state.isPastDay, actions, reminders, onAddReminder)
        LocalNotice.current()
    }
}

@Composable
@Suppress("LongParameterList")
fun TodayScreen(
    state: TodayUiState,
    onToggleExpanded: (Long) -> Unit,
    onAnswer: (Long, TodaySlot, InAppEntryStatus) -> Unit,
    onClearAnswer: (Long, TodaySlot) -> Unit = { _, _ -> },
    onNotificationPermissionRequested: () -> Unit = {},
    onPreviousDay: () -> Unit = {},
    onNextDay: () -> Unit = {},
    onToday: () -> Unit = {},
    onNote: (PracticeNote) -> Unit = {},
    reminders: ReminderControls? = null,
    onOpenPractice: (Long) -> Unit = {},
    onAddReminder: () -> Unit = {},
    onStartSitting: (Long, String, TodaySlot) -> Unit = { _, _, _ -> },
) {
    val dialogs = remember { TodayDialogState() }
    val answer: (ChangeDialogTarget, InAppEntryStatus) -> Unit = { target, status ->
        if (status == InAppEntryStatus.COMPLETED && target.type == PracticeType.COUNT) {
            dialogs.malas = target
        } else {
            onAnswer(target.practiceId, target.slot.copy(value = null), status)
            if (status == InAppEntryStatus.COMPLETED) dialogs.note = target
        }
    }
    val actions = remember(state.isPastDay, onToggleExpanded, onOpenPractice) {
        SlotActions(
            onOpenChangeDialog = { row, slot -> dialogs.change = ChangeDialogTarget(row, slot) },
            onToggleExpanded = onToggleExpanded,
            onOpenPractice = onOpenPractice,
            isPastDay = state.isPastDay,
        )
    }
    val headerActions = TodayHeaderActions(
        onPreviousDay = onPreviousDay,
        onNextDay = onNextDay,
        onToday = onToday,
    )
    ChangeDialog(dialogs, state.isPastDay, answer, onClearAnswer, onStartSitting)
    AmountDialogs(dialogs, onAnswer)
    NoteDialog(dialogs, state.date, onNote)
    Scaffold(
        topBar = { TodayTopBar(state, headerActions, reminders, onAddReminder) },
    ) { padding ->
        Box(modifier = Modifier.padding(padding)) {
            TodayContent(state, actions, onAddReminder, onNotificationPermissionRequested)
        }
    }
}

/** The left edge of every row, header and banner of Today. */
val ROW_CONTENT_INSET = Spacing.lg

/** What a row can call. On a past day ([isPastDay]) a practice can only be answered, not done. */
data class SlotActions(
    /** For the answer of a time: a new one or another one. */
    val onOpenChangeDialog: (TodayPracticeRow, TodaySlot) -> Unit,
    val onToggleExpanded: (Long) -> Unit,
    val onOpenPractice: (Long) -> Unit = {},
    val isPastDay: Boolean = false,
)

/** The time whose dialog is open; the row may be gone from the list by the time it is drawn. */
private data class ChangeDialogTarget(
    val practiceId: Long,
    val practiceName: String,
    val type: PracticeType,
    val slot: TodaySlot,
) {
    constructor(row: TodayPracticeRow, slot: TodaySlot) : this(row.practiceId, row.practiceName, row.goal.type, slot)
}

private class TodayDialogState {
    /** The time whose dialog is open. */
    var change by mutableStateOf<ChangeDialogTarget?>(null)

    /** A "Yes" on a practice that counts malas needs the number first, wherever it was given. */
    var malas by mutableStateOf<ChangeDialogTarget?>(null)
    var minutes by mutableStateOf<ChangeDialogTarget?>(null)

    /** Just answered with "Yes": what was practised can be added. */
    var note by mutableStateOf<ChangeDialogTarget?>(null)
}

@Composable
private fun ChangeDialog(
    dialogs: TodayDialogState,
    isPastDay: Boolean,
    onAnswer: (ChangeDialogTarget, InAppEntryStatus) -> Unit,
    onClearAnswer: (Long, TodaySlot) -> Unit,
    onStartSitting: (Long, String, TodaySlot) -> Unit,
) {
    val target = dialogs.change ?: return
    val wasSat = target.type == PracticeType.TIMED && target.slot.status == EntryStatus.COMPLETED
    // Only an open time of a timed practice can be begun: the occurrence is what the sitting answers.
    val canBegin = target.type == PracticeType.TIMED && !isPastDay &&
        target.slot.occurrenceId != null && target.slot.status == EntryStatus.UNKNOWN
    ChangeAnswerDialog(
        practiceName = target.practiceName,
        current = target.slot.status,
        showNotAnsweredOption = !isPastDay && target.slot.status != EntryStatus.UNKNOWN,
        onBegin = {
            onStartSitting(target.practiceId, target.practiceName, target.slot)
            dialogs.change = null
        }.takeIf { canBegin },
        onSelect = { status ->
            onAnswer(target, status)
            dialogs.change = null
        },
        onClear = {
            onClearAnswer(target.practiceId, target.slot)
            dialogs.change = null
        },
        onDismiss = { dialogs.change = null },
        onChangeMinutes = {
            dialogs.minutes = target
            dialogs.change = null
        }.takeIf { wasSat },
    )
}

/** How many malas a "Yes" means, or how long the sitting behind one was. */
@Composable
private fun AmountDialogs(dialogs: TodayDialogState, onAnswer: (Long, TodaySlot, InAppEntryStatus) -> Unit) {
    dialogs.malas?.let { target ->
        MalaAndNoteDialog(
            practiceName = target.practiceName,
            initial = target.slot.value,
            initialNote = target.slot.note,
            onConfirm = { malas, note ->
                val slot = target.slot.copy(value = malas, note = note)
                onAnswer(target.practiceId, slot, InAppEntryStatus.COMPLETED)
                dialogs.malas = null
            },
            onDismiss = { dialogs.malas = null },
        )
    }
    dialogs.minutes?.let { target ->
        val time = target.slot.minuteOfDay?.let { rememberTimeOfDayFormat().format(it) }
        SittingMinutesDialog(
            practiceName = target.practiceName,
            sittings = listOf(SittingLength(0, time, target.slot.minutes)),
            onSave = { changed ->
                changed.values.firstOrNull()?.let {
                    onAnswer(target.practiceId, target.slot.copy(minutes = it), InAppEntryStatus.COMPLETED)
                }
                dialogs.minutes = null
            },
            onDismiss = { dialogs.minutes = null },
        )
    }
}

/** Comes after the "Yes" is recorded, so closing it leaves that as it is. */
@Composable
private fun NoteDialog(dialogs: TodayDialogState, date: LocalDate, onNote: (PracticeNote) -> Unit) {
    dialogs.note?.let { target ->
        // The day may turn while it is open.
        val answered = remember(target) { date }
        PracticeNoteDialog(
            practiceName = target.practiceName,
            initial = target.slot.note,
            onSave = {
                onNote(PracticeNote(target.practiceId, answered, target.slot.slotId, it))
                dialogs.note = null
            },
            onDismiss = { dialogs.note = null },
        )
    }
}

@Composable
private fun TodayContent(
    state: TodayUiState,
    actions: SlotActions,
    onAddReminder: () -> Unit,
    onNotificationPermissionRequested: () -> Unit,
) {
    // Not one `LazyColumn`: `fillParentMaxSize` ignores the banners above, so the text would not be centred in what is
    // left.
    if (state.rows.isEmpty()) {
        Column(modifier = Modifier.fillMaxSize()) {
            TodayPermissionBanners(state, onNotificationPermissionRequested)
            when {
                state.isPastDay -> TodayEmptyState(stringResource(Str.today_empty_past), Modifier.weight(1f))
                state.hasNoReminder ->
                    TodayEmptyState(stringResource(Str.today_empty), Modifier.weight(1f), onAddReminder)
            }
        }
        return
    }
    // The room belongs to the list's content, so a short list is not pushed up.
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(PracticeRowGap),
    ) {
        item { TodayPermissionBanners(state, onNotificationPermissionRequested) }
        items(state.rows, key = { it.practiceId }) { row ->
            TodayPracticeRow(row, row.practiceId in state.expandedPracticeIds, state.minuteNow, actions)
        }
    }
}
