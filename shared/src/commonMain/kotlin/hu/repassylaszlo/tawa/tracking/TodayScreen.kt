package hu.repassylaszlo.tawa.tracking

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
import hu.repassylaszlo.tawa.core.ui.platform.tawaViewModel
import hu.repassylaszlo.tawa.core.ui.rememberTimeOfDayFormat
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import hu.repassylaszlo.tawa.domain.model.EntryStatus
import hu.repassylaszlo.tawa.domain.model.PracticeType
import java.time.LocalDate

@Composable
@Suppress("LongParameterList")
fun TodayRoute(
    reminders: ReminderControls? = null,
    onStartSitting: ((TodayPracticeRow, TodaySlot) -> Unit)? = null,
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
        onStartSitting = onStartSitting,
        onNote = viewModel.keepNote,
        reminders = reminders,
        onOpenPractice = onOpenPractice,
        onAddReminder = { choosesPractice = true },
    )
}

@Composable
private fun TodayTopBar(
    state: TodayUiState,
    progress: TodayProgress,
    actions: TodayHeaderActions,
    reminders: ReminderControls?,
    onAddReminder: () -> Unit,
) {
    Column {
        TodayHeader(state.date, state.isPastDay, progress, actions, reminders, onAddReminder)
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
    onStartSitting: ((TodayPracticeRow, TodaySlot) -> Unit)? = null,
    onNote: (PracticeNote) -> Unit = {},
    reminders: ReminderControls? = null,
    onOpenPractice: (Long) -> Unit = {},
    onAddReminder: () -> Unit = {},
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
    // A sitting is recorded on the day it is sat, so a past day has no countdown to start.
    val startSitting = onStartSitting.takeUnless { state.isPastDay }
    val actions = remember(onAnswer, onToggleExpanded, startSitting) {
        SlotActions(
            onAnswer = { row, slot, status -> answer(ChangeDialogTarget(row, slot), status) },
            onOpenChangeDialog = { row, slot -> dialogs.change = ChangeDialogTarget(row, slot) },
            onToggleExpanded = onToggleExpanded,
            onStartSitting = startSitting,
            onAddMala = { row, slot ->
                onAnswer(row.practiceId, slot.copy(value = 1, note = null), InAppEntryStatus.COMPLETED)
            },
            onOpenPractice = onOpenPractice,
        )
    }
    val headerActions = TodayHeaderActions(
        onPreviousDay = onPreviousDay,
        onNextDay = onNextDay,
        onToday = onToday,
    )
    val progress = remember(state.rows) { todayProgress(state.rows) }
    ChangeDialog(dialogs, state.isPastDay, answer, onClearAnswer)
    AmountDialogs(dialogs, onAnswer)
    NoteDialog(dialogs, state.date, onNote)
    Scaffold(
        topBar = { TodayTopBar(state, progress, headerActions, reminders, onAddReminder) },
    ) { padding ->
        Box(modifier = Modifier.padding(padding)) {
            TodayContent(state, actions, onAddReminder, onNotificationPermissionRequested)
        }
    }
}

/** The left edge of every row, header and banner of Today. */
val ROW_CONTENT_INSET = Spacing.lg

/**
 * What a row can call. [onOpenChangeDialog] is for an answered time; [onStartSitting] is `null` where no countdown can
 * be started.
 */
data class SlotActions(
    val onAnswer: (TodayPracticeRow, TodaySlot, InAppEntryStatus) -> Unit,
    val onOpenChangeDialog: (TodayPracticeRow, TodaySlot) -> Unit,
    val onToggleExpanded: (Long) -> Unit,
    val onStartSitting: ((TodayPracticeRow, TodaySlot) -> Unit)? = null,
    /** Answers with one mala. */
    val onAddMala: (TodayPracticeRow, TodaySlot) -> Unit = { _, _ -> },
    val onOpenPractice: (Long) -> Unit = {},
)

/** The answered time whose dialog is open; the row may be gone from the list by the time it is drawn. */
private data class ChangeDialogTarget(
    val practiceId: Long,
    val practiceName: String,
    val type: PracticeType,
    val slot: TodaySlot,
) {
    constructor(row: TodayPracticeRow, slot: TodaySlot) : this(row.practiceId, row.practiceName, row.goal.type, slot)
}

private class TodayDialogState {
    /** The answered time whose dialog is open. */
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
) {
    val target = dialogs.change ?: return
    val wasSat = target.type == PracticeType.TIMED && target.slot.status == EntryStatus.COMPLETED
    ChangeAnswerDialog(
        practiceName = target.practiceName,
        current = target.slot.status,
        showNotAnsweredOption = !isPastDay,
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
    ) {
        item { TodayPermissionBanners(state, onNotificationPermissionRequested) }
        state.sections.forEach { section ->
            item(key = "section-header-${section.kind}") { TodaySectionHeader(section.kind, state.isPastDay) }
            items(section.rows, key = { it.practiceId }) { row ->
                val expanded = row.practiceId in state.expandedPracticeIds
                TodayPracticeRow(row, section.kind, expanded, state.minuteNow, actions)
            }
        }
    }
}
