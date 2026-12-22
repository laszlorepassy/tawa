@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package hu.repassylaszlo.tawa.practice

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.ui.component.PracticeDot
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.theme.Spacing

/** The row's left inset, the same as on Today. */
private val ROW_INSET = Spacing.lg

/** The gap between the dot and the name, the same as on Today. */
private val DOT_TEXT_GAP = 14.dp

/** A one-line row is still a comfortable 64dp target, as on Today. */
private val ROW_MIN_HEIGHT = 64.dp

@Composable
fun PracticeListRoute(
    onBack: () -> Unit,
    onCreatePractice: () -> Unit,
    onEditPractice: (Long) -> Unit,
    viewModel: PracticeListViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    PracticeListScreen(
        state = state,
        actions = PracticeListActions(
            onBack = onBack,
            onToggleShowArchived = viewModel::toggleShowArchived,
            onArchiveToggle = viewModel::setArchived,
            onCreatePractice = onCreatePractice,
            onEditPractice = onEditPractice,
            onDeletePractice = viewModel::delete,
        ),
    )
}

/** [PracticeListScreen]'s callbacks. [onDeletePractice] is called only after the user has confirmed. */
data class PracticeListActions(
    /** The way out of the list, for the top bar's arrow and the system's back gesture. */
    val onBack: () -> Unit,
    val onToggleShowArchived: () -> Unit,
    val onArchiveToggle: (Long, Boolean) -> Unit,
    val onCreatePractice: () -> Unit,
    val onEditPractice: (Long) -> Unit,
    val onDeletePractice: (Long) -> Unit = {},
)

@Composable
fun PracticeListScreen(state: PracticeListUiState, actions: PracticeListActions) {
    var pendingDeleteId by rememberSaveable { mutableStateOf<Long?>(null) }
    val pendingDeletePractice = state.items.firstOrNull { it.practice.id == pendingDeleteId }?.practice
    BackHandler(enabled = pendingDeletePractice == null, onBack = actions.onBack)
    if (pendingDeletePractice != null) {
        DeletePracticeDialog(
            practiceName = pendingDeletePractice.name,
            entryCount = state.entryCounts[pendingDeletePractice.id] ?: 0,
            onConfirm = {
                actions.onDeletePractice(pendingDeletePractice.id)
                pendingDeleteId = null
            },
            onDismiss = { pendingDeleteId = null },
        )
    }
    Scaffold(
        topBar = { PracticeListTopBar(actions.onBack) },
        floatingActionButton = { PracticeListFab(actions.onCreatePractice) },
    ) { padding ->
        Box(modifier = Modifier.padding(padding)) {
            PracticeListContent(state, actions, onRequestDelete = { pendingDeleteId = it })
        }
    }
}

@Composable
private fun PracticeListTopBar(onBack: () -> Unit) {
    TopAppBar(
        title = { Text(stringResource(R.string.practice_list_title)) },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(TawaIcons.ChevronStart, contentDescription = stringResource(R.string.action_back))
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            scrolledContainerColor = MaterialTheme.colorScheme.background,
        ),
    )
}

@Composable
private fun PracticeListFab(onCreatePractice: () -> Unit) {
    FloatingActionButton(
        onClick = onCreatePractice,
    ) {
        Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.practice_list_add_practice))
    }
}

@Composable
private fun PracticeListContent(
    state: PracticeListUiState,
    actions: PracticeListActions,
    onRequestDelete: (Long) -> Unit,
) {
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item {
            ShowArchivedRow(state.showArchived, actions.onToggleShowArchived)
            HorizontalDivider(modifier = Modifier.padding(horizontal = ROW_INSET))
        }
        if (state.items.isEmpty()) {
            item {
                val emptyRes = if (state.showArchived) {
                    R.string.practice_list_empty_archived
                } else {
                    R.string.practice_list_empty_active
                }
                Text(
                    stringResource(emptyRes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(ROW_INSET),
                )
            }
        }
        items(state.items, key = { it.practice.id }) { item ->
            PracticeRow(item, actions.onArchiveToggle, actions.onEditPractice, onRequestDelete)
        }
    }
}

/** The whole row toggles, so the switch itself takes no clicks. */
@Composable
private fun ShowArchivedRow(showArchived: Boolean, onToggleShowArchived: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(
                value = showArchived,
                onValueChange = { onToggleShowArchived() },
                role = Role.Switch,
            )
            .padding(ROW_INSET),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.practice_list_show_archived),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Switch(checked = showArchived, onCheckedChange = null)
    }
}

/** One row: dot, name, reminder subtitle and overflow menu. */
@Composable
private fun PracticeRow(
    item: PracticeListItem,
    onArchiveToggle: (Long, Boolean) -> Unit,
    onEditPractice: (Long) -> Unit,
    onRequestDelete: (Long) -> Unit,
) {
    val practice = item.practice
    var menuExpanded by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onEditPractice(practice.id) }
            .heightIn(min = ROW_MIN_HEIGHT)
            .padding(start = ROW_INSET, end = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PracticeDot(practice.colorArgb)
        Spacer(Modifier.width(DOT_TEXT_GAP))
        Column(modifier = Modifier.weight(1f).padding(vertical = Spacing.md)) {
            Text(
                practice.name,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            ReminderSummary(item.slots)
        }
        Box {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(
                    Icons.Filled.MoreVert,
                    contentDescription = stringResource(R.string.practice_list_more_options),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            PracticeRowMenu(
                expanded = menuExpanded,
                archived = practice.archived,
                onDismiss = { menuExpanded = false },
                onChoice = { choice ->
                    when (choice) {
                        RowMenuChoice.ARCHIVE_TOGGLE -> onArchiveToggle(practice.id, !practice.archived)
                        RowMenuChoice.DELETE -> onRequestDelete(practice.id)
                    }
                },
            )
        }
    }
}

/** The overflow menu's two items, in their on-screen order. */
private enum class RowMenuChoice { ARCHIVE_TOGGLE, DELETE }

/** Each item closes the menu first. */
@Composable
private fun PracticeRowMenu(
    expanded: Boolean,
    archived: Boolean,
    onDismiss: () -> Unit,
    onChoice: (RowMenuChoice) -> Unit,
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
    ) {
        val archiveRes = if (archived) R.string.practice_list_unarchive else R.string.practice_list_archive
        MenuItem(stringResource(archiveRes), MaterialTheme.colorScheme.onSurface) {
            onDismiss()
            onChoice(RowMenuChoice.ARCHIVE_TOGGLE)
        }
        MenuItem(stringResource(R.string.practice_list_delete), MaterialTheme.colorScheme.error) {
            onDismiss()
            onChoice(RowMenuChoice.DELETE)
        }
    }
}

@Composable
private fun MenuItem(label: String, color: Color, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label, style = MaterialTheme.typography.bodyLarge) },
        onClick = onClick,
        colors = MenuDefaults.itemColors(textColor = color),
    )
}

/** Confirms the deletion, naming the practice and how many answers go with it. */
@Composable
private fun DeletePracticeDialog(practiceName: String, entryCount: Int, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.practice_delete_dialog_title, practiceName)) },
        text = {
            Text(
                pluralStringResource(R.plurals.practice_delete_dialog_body, entryCount, entryCount),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text(stringResource(R.string.practice_delete_dialog_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}
