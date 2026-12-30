@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package hu.repassylaszlo.tawa.practice

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import hu.repassylaszlo.tawa.core.ui.component.PracticeRowGap
import hu.repassylaszlo.tawa.core.ui.component.ScreenTopBar
import hu.repassylaszlo.tawa.core.ui.component.practiceRow
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.platform.BackHandler
import hu.repassylaszlo.tawa.core.ui.platform.tawaViewModel
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import hu.repassylaszlo.tawa.domain.model.EntryStatus
import hu.repassylaszlo.tawa.domain.model.Practice
import hu.repassylaszlo.tawa.domain.model.PracticeType
import hu.repassylaszlo.tawa.tracking.AnsweredStatusRow
import hu.repassylaszlo.tawa.tracking.Detail
import hu.repassylaszlo.tawa.tracking.PracticesTodayViewModel
import hu.repassylaszlo.tawa.tracking.TodayPracticeRow
import hu.repassylaszlo.tawa.tracking.malaGoal
import hu.repassylaszlo.tawa.tracking.MantraStats
import hu.repassylaszlo.tawa.tracking.MantrasViewModel
import hu.repassylaszlo.tawa.tracking.malasOfGoalText
import hu.repassylaszlo.tawa.tracking.mantraSummary

/** Where a row's content starts, the same inset as on the Reminders screen. */
private val ROW_INSET = Spacing.lg

private val DOT_TEXT_GAP = 14.dp

/** A one-line row is still a comfortable 64dp target, as on the Reminders screen. */
private val ROW_MIN_HEIGHT = 64.dp

/** The screen the app opens on. */
@Suppress("LongParameterList")
@Composable
fun PracticeListRoute(
    onOpen: (Long) -> Unit,
    onCreate: () -> Unit,
    onOpenFree: () -> Unit,
    viewModel: PracticeListViewModel = tawaViewModel(),
    today: PracticesTodayViewModel = tawaViewModel(),
    mantrasViewModel: MantrasViewModel = tawaViewModel(),
) {
    val mantras by mantrasViewModel.mantras.collectAsState()
    val state by viewModel.uiState.collectAsState()
    val rows by today.rows.collectAsState()
    PracticeListScreen(
        state = state,
        rows = rows,
        mantras = mantras.orEmpty().associateBy { it.practiceId },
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

/** [rows] say what is done today, by practice id. */
@Composable
fun PracticeListScreen(
    state: PracticeListUiState,
    actions: PracticeListActions,
    rows: Map<Long, TodayPracticeRow> = emptyMap(),
    mantras: Map<Long, MantraStats> = emptyMap(),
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
                ActivePractices(practices, actions, rows, mantras)
            }
        }
    }
}

@Composable
private fun ActivePractices(
    practices: List<Practice>,
    actions: PracticeListActions,
    rows: Map<Long, TodayPracticeRow>,
    mantras: Map<Long, MantraStats>,
) {
    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(PracticeRowGap)) {
        if (practices.isEmpty()) {
            item {
                EmptyText(Str.practice_list_empty_active)
                FilledTonalButton(onClick = actions.onCreate, modifier = Modifier.padding(horizontal = ROW_INSET)) {
                    Text("+ ${stringResource(Str.practice_list_add_practice)}")
                }
            }
        }
        items(practices, key = { it.id }) { practice ->
            val row = rows[practice.id]
            val isDone = row?.goalMet == true
            PracticeRow(
                practice.name,
                practice.colorArgb,
                practiceInfo(practice, row, mantras[practice.id]),
                Modifier.practiceRow(isDone).clickable { actions.onOpen(practice.id) },
            ) {
                if (isDone) {
                    Box(Modifier.padding(end = ROW_INSET - Spacing.md)) { AnsweredStatusRow(EntryStatus.COMPLETED) }
                }
            }
        }
        item { FreeTimerRow(actions.onOpenFree) }
    }
}

/** Always the last one. It looks like a practice but is none, just a timer: it has no goal, so it is never done. */
@Composable
private fun FreeTimerRow(onOpen: () -> Unit) = PracticeRow(
    name = stringResource(Str.timer_open_practice),
    colorArgb = MaterialTheme.colorScheme.outline.toArgb(),
    info = stringResource(Str.free_timer_supporting),
    modifier = Modifier.practiceRow(isDone = false).clickable(onClick = onOpen),
)

/** The length of a sitting, today's malas, or whether it is done today; with a weekly goal, how the week stands. */
@Composable
private fun practiceInfo(
    practice: Practice,
    row: TodayPracticeRow?,
    mantra: MantraStats?,
): String {
    val week = row?.week?.let { stringResource(Str.week_progress, it.done, it.target) }
    val today = when (practice.practiceType) {
        PracticeType.TIMED -> if (week == null) {
            stringResource(Str.practice_list_timed, practice.timerMinutes, row?.done ?: 0, practice.goal.target)
        } else {
            stringResource(Str.minutes_value, practice.timerMinutes)
        }

        PracticeType.COUNT ->
            mantra?.let { mantraSummary(it, practice.malaGoal) } ?: malasOfGoalText(row?.done ?: 0, practice.malaGoal)
        PracticeType.UNTIMED -> doneTodayText(row)
    }
    return listOfNotNull(today, week).joinToString(" · ")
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
