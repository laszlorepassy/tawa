@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package hu.repassylaszlo.tawa.practice

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import hu.repassylaszlo.tawa.core.ui.component.MenuTopBar
import hu.repassylaszlo.tawa.core.ui.component.MoreButton
import hu.repassylaszlo.tawa.core.ui.component.MoreItem
import hu.repassylaszlo.tawa.core.ui.component.PracticeDot
import hu.repassylaszlo.tawa.core.ui.component.RoundIconButton
import hu.repassylaszlo.tawa.core.ui.component.RoundTextButton
import hu.repassylaszlo.tawa.core.ui.component.ScreenTopBar
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.platform.BackHandler
import hu.repassylaszlo.tawa.core.ui.platform.tawaViewModel
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import hu.repassylaszlo.tawa.domain.model.Practice
import hu.repassylaszlo.tawa.domain.model.PracticeType
import hu.repassylaszlo.tawa.reminding.SittingViewModel
import hu.repassylaszlo.tawa.tracking.Detail
import hu.repassylaszlo.tawa.tracking.FinishedNoteDialog
import hu.repassylaszlo.tawa.tracking.MantrasViewModel
import hu.repassylaszlo.tawa.tracking.PracticesTodayViewModel
import hu.repassylaszlo.tawa.tracking.TodayPracticeRow
import hu.repassylaszlo.tawa.tracking.malaGoal
import hu.repassylaszlo.tawa.tracking.malasOfGoalText

/** Where a row's content starts, the same inset as on the Reminders screen. */
private val ROW_INSET = Spacing.lg

private val DOT_TEXT_GAP = 14.dp

/** A one-line row is still a comfortable 64dp target, as on the Reminders screen. */
private val ROW_MIN_HEIGHT = 64.dp

/** The screen the app opens on. */
@Suppress("LongParameterList")
@Composable
fun PracticeListRoute(
    sittings: SittingViewModel,
    onOpen: (Long) -> Unit,
    onCreate: () -> Unit,
    onOpenFree: () -> Unit,
    viewModel: PracticeListViewModel = tawaViewModel(),
    today: PracticesTodayViewModel = tawaViewModel(),
    mantras: MantrasViewModel = tawaViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val rows by today.rows.collectAsState()
    FinishedNoteDialog(today)
    val doing = PracticeDoing(
        rows = rows,
        onStart = sittings::start,
        onAddMala = mantras::addMala,
        onFinish = today::finish,
    )
    PracticeListScreen(
        state = state,
        doing = doing,
        actions = PracticeListActions(
            onOpen = onOpen,
            onCreate = onCreate,
            onOpenFree = onOpenFree,
            onArrange = viewModel::arrange,
            onToggleShowArchived = viewModel::toggleShowArchived,
            onRestore = { viewModel.setArchived(it, false) },
            onDelete = viewModel::delete,
        ),
    )
}

/** [PracticeListScreen]'s callbacks, most with the id of a practice. */
data class PracticeListActions(
    val onOpen: (Long) -> Unit = {},
    val onCreate: () -> Unit = {},
    /** The free timer, which is no practice. */
    val onOpenFree: () -> Unit = {},
    /** Gets the ids in their new order. */
    val onArrange: (List<Long>) -> Unit = {},
    val onToggleShowArchived: () -> Unit = {},
    val onRestore: (Long) -> Unit = {},
    /** Called only after the user has confirmed. */
    val onDelete: (Long) -> Unit = {},
)

/** What the rows can do with one tap, and what they say of today. [rows] are by practice id. */
data class PracticeDoing(
    val rows: Map<Long, TodayPracticeRow> = emptyMap(),
    val onStart: (Long) -> Unit = {},
    val onAddMala: (Long) -> Unit = {},
    val onFinish: (TodayPracticeRow) -> Unit = {},
)

@Composable
fun PracticeListScreen(
    state: PracticeListUiState,
    actions: PracticeListActions,
    doing: PracticeDoing = PracticeDoing(),
) {
    if (state.showArchived) {
        ArchivedPractices(state, actions)
        return
    }
    var isOrdering by rememberSaveable { mutableStateOf(false) }
    val practices = state.items.map { it.practice }
    BackHandler(enabled = isOrdering) { isOrdering = false }
    Scaffold(
        topBar = {
            MenuTopBar(stringResource(Str.menu_practices)) {
                if (isOrdering) {
                    TextButton(onClick = { isOrdering = false }) { Text(stringResource(Str.practice_order_done)) }
                } else {
                    val create = MoreItem(stringResource(Str.practice_list_add_practice), onClick = actions.onCreate)
                    val order = MoreItem(stringResource(Str.practice_order)) { isOrdering = true }
                    val archived =
                        MoreItem(stringResource(Str.practice_list_archived), onClick = actions.onToggleShowArchived)
                    MoreButton(
                        listOfNotNull(
                            create.takeIf { practices.isNotEmpty() },
                            order.takeIf { practices.size > 1 },
                            archived,
                        ),
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            if (isOrdering) {
                PracticeOrderList(practices, actions.onArrange)
            } else if (state.isLoaded) {
                ActivePractices(practices, actions, doing)
            }
        }
    }
}

@Composable
private fun ActivePractices(practices: List<Practice>, actions: PracticeListActions, doing: PracticeDoing) =
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        if (practices.isEmpty()) {
            item {
                EmptyText(Str.practice_list_empty_active)
                FilledTonalButton(onClick = actions.onCreate, modifier = Modifier.padding(horizontal = ROW_INSET)) {
                    Text("+ ${stringResource(Str.practice_list_add_practice)}")
                }
            }
        }
        items(practices, key = { it.id }) { practice ->
            PracticeRow(
                practice.name,
                practice.colorArgb,
                practiceInfo(practice, doing),
                Modifier.clickable { actions.onOpen(practice.id) },
            ) {
                PracticeAction(practice, doing, onOpen = { actions.onOpen(practice.id) })
            }
        }
        item { FreeTimerRow(actions.onOpenFree) }
    }

/**
 * Always the last one. It looks like a practice, only on a ground of its own, as it is none: just a timer. Its button
 * opens the timer like the row does, for a sitting to be set up before it begins.
 */
@Composable
private fun FreeTimerRow(onOpen: () -> Unit) = PracticeRow(
    name = stringResource(Str.timer_open_practice),
    colorArgb = MaterialTheme.colorScheme.outline.toArgb(),
    info = stringResource(Str.free_timer_supporting),
    modifier = Modifier.background(MaterialTheme.colorScheme.surfaceContainer).clickable(onClick = onOpen),
) {
    RoundIconButton(TawaIcons.Play, stringResource(Str.free_timer_open_a11y), onClick = onOpen)
}

/** The length of a sitting, today's malas, or whether it is done today. */
@Composable
private fun practiceInfo(practice: Practice, doing: PracticeDoing): String {
    val row = doing.rows[practice.id]
    return when (practice.practiceType) {
        PracticeType.TIMED ->
            stringResource(Str.practice_list_timed, practice.timerMinutes, row?.done ?: 0, practice.dailyGoal)

        PracticeType.COUNT -> malasOfGoalText(row?.done ?: 0, practice.malaGoal)
        PracticeType.UNTIMED -> doneTodayText(row)
    }
}

/**
 * What is done most often with the practice: its sitting begins, it gets a mala, or it is done. When all of it is done
 * today the tick only opens its page, where that can be taken back.
 */
@Composable
private fun PracticeAction(practice: Practice, doing: PracticeDoing, onOpen: () -> Unit) = when (practice.practiceType) {
    PracticeType.TIMED -> RoundIconButton(TawaIcons.Play, stringResource(Str.today_start_a11y, practice.name)) {
        doing.onStart(practice.id)
    }

    PracticeType.COUNT -> RoundTextButton("+1", stringResource(Str.mantras_add_one_a11y, practice.name)) {
        doing.onAddMala(practice.id)
    }

    PracticeType.UNTIMED -> doing.rows[practice.id]?.let { row ->
        val label = if (row.settled) Str.practice_done_a11y else Str.practice_finish_a11y
        RoundIconButton(TawaIcons.Check, stringResource(label, practice.name), isOn = row.settled) {
            if (row.settled) onOpen() else doing.onFinish(row)
        }
    } ?: Unit
}

@Composable
private fun PracticeRow(
    name: String,
    colorArgb: Int,
    info: String?,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit = {},
) = Row(
    modifier = modifier.fillMaxWidth().heightIn(min = ROW_MIN_HEIGHT).padding(start = ROW_INSET, end = Spacing.md),
    verticalAlignment = Alignment.CenterVertically,
) {
    PracticeDot(colorArgb)
    Spacer(Modifier.width(DOT_TEXT_GAP))
    Column(modifier = Modifier.weight(1f).padding(vertical = Spacing.sm).padding(end = Spacing.sm)) {
        Text(
            name,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        info?.let { Detail(it) }
    }
    trailing()
}

@Composable
private fun EmptyText(text: Str) = Detail(stringResource(text), Modifier.padding(ROW_INSET))

/** The archived practices, to be restored or deleted. */
@Composable
private fun ArchivedPractices(state: PracticeListUiState, actions: PracticeListActions) {
    var deletingId by rememberSaveable { mutableStateOf<Long?>(null) }
    BackHandler(onBack = actions.onToggleShowArchived)
    state.items.find { it.practice.id == deletingId }?.practice?.let { practice ->
        DeletePracticeQuestion(
            practice = practice,
            entries = state.entryCounts[practice.id] ?: 0,
            onDismiss = { deletingId = null },
            onConfirm = {
                actions.onDelete(practice.id)
                deletingId = null
            },
        )
    }
    Scaffold(
        topBar = {
            ScreenTopBar(
                title = { Text(stringResource(Str.practice_list_archived)) },
                navigationIcon = TawaIcons.ChevronStart,
                navigationLabel = stringResource(Str.action_back),
                onNavigate = actions.onToggleShowArchived,
            )
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize()) {
            if (state.items.isEmpty()) item { EmptyText(Str.practice_list_empty_archived) }
            items(state.items.map { it.practice }, key = { it.id }) { practice ->
                PracticeRow(practice.name, practice.colorArgb, info = null) {
                    MoreButton(
                        listOf(
                            MoreItem(stringResource(Str.practice_list_unarchive)) { actions.onRestore(practice.id) },
                            MoreItem(stringResource(Str.practice_list_delete), isDestructive = true) {
                                deletingId = practice.id
                            },
                        ),
                    )
                }
            }
        }
    }
}

/** Confirms the deletion, naming the practice; [body] says what goes with it. */
@Composable
fun DeletePracticeDialog(practiceName: String, body: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Str.practice_delete_dialog_title, practiceName)) },
        text = {
            Text(body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text(stringResource(Str.practice_delete_dialog_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Str.action_cancel)) }
        },
    )
}
