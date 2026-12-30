package hu.repassylaszlo.tawa.practice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import hu.repassylaszlo.tawa.core.ui.platform.tawaViewModel
import hu.repassylaszlo.tawa.core.ui.text.Plural
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.pluralStringResource
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import hu.repassylaszlo.tawa.domain.model.Practice
import hu.repassylaszlo.tawa.domain.model.PracticeType
import hu.repassylaszlo.tawa.tracking.MantrasViewModel
import hu.repassylaszlo.tawa.tracking.malasText

/** Archives or deletes a practice at the end of its form, and then it is [onGone]. Both ask first. */
@Composable
fun PracticeRemoval(
    practiceId: Long,
    isDirty: Boolean,
    onGone: () -> Unit,
    viewModel: PracticeListViewModel = tawaViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val practice = state.active.find { it.practice.id == practiceId }?.practice
    var isDeleting by rememberSaveable { mutableStateOf(false) }
    if (isDeleting && practice != null) {
        DeletePracticeQuestion(practice, state.entryCounts[practiceId] ?: 0, onDismiss = { isDeleting = false }) {
            isDeleting = false
            viewModel.delete(practiceId)
            onGone()
        }
    }
    var isArchiving by rememberSaveable { mutableStateOf(false) }
    if (isArchiving) {
        ArchiveQuestion(isDirty, onDismiss = { isArchiving = false }) {
            isArchiving = false
            viewModel.setArchived(practiceId, true)
            onGone()
        }
    }
    PracticeRemovalButtons(onArchive = { isArchiving = true }, onDelete = { isDeleting = true })
}

/** Also says that what is not saved is lost, if the form [isDirty]. */
@Composable
private fun ArchiveQuestion(isDirty: Boolean, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    val lost = stringResource(Str.practice_archive_unsaved).takeIf { isDirty }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Str.practice_archive_title)) },
        text = { Text(listOfNotNull(stringResource(Str.practice_archive_body), lost).joinToString(" ")) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(Str.practice_list_archive)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Str.action_cancel)) } },
    )
}

@Composable
fun PracticeRemovalButtons(onArchive: () -> Unit, onDelete: () -> Unit) {
    FlowRow(
        modifier = Modifier.padding(vertical = Spacing.xl),
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        OutlinedButton(onClick = onArchive) { Text(stringResource(Str.practice_list_archive)) }
        OutlinedButton(
            onClick = onDelete,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
        ) { Text(stringResource(Str.practice_list_delete)) }
    }
}

/** Says what is lost with the [practice]: all the malas of a mantra, or else its [entries]. */
@Composable
fun DeletePracticeQuestion(practice: Practice, entries: Int, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    val body = if (practice.practiceType == PracticeType.COUNT) {
        // Not shown before the total is read.
        stringResource(Str.mantras_delete_body, malasText(totalOf(practice.id) ?: return))
    } else {
        pluralStringResource(Plural.practice_delete_dialog_body, entries, entries)
    }
    DeletePracticeDialog(practice.name, body, onConfirm, onDismiss)
}

@Composable
private fun totalOf(practiceId: Long, viewModel: MantrasViewModel = tawaViewModel()): Int? {
    val total by remember(viewModel, practiceId) { viewModel.total(practiceId) }.collectAsState(null)
    return total
}

/**
 * For a practice that is not in the list: archived or deleted, here or on another device; or only just made, and not
 * in the list yet. The store tells which.
 */
@Composable
internal fun LeaveIfGone(
    practiceId: Long,
    list: PracticeListUiState,
    viewModel: PracticeListViewModel,
    leave: () -> Unit,
) {
    if (list.isLoaded) LaunchedEffect(list.active) { if (viewModel.isGone(practiceId)) leave() }
}
