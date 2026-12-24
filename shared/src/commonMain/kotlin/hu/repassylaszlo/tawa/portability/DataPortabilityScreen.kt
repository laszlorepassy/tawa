package hu.repassylaszlo.tawa.portability

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import hu.repassylaszlo.tawa.core.ui.component.SectionHeader
import hu.repassylaszlo.tawa.core.ui.component.SettingsNavigationRow
import hu.repassylaszlo.tawa.core.ui.component.SettingsRowDivider
import hu.repassylaszlo.tawa.core.ui.platform.PickedFile
import hu.repassylaszlo.tawa.core.ui.platform.rememberOpenPicker
import hu.repassylaszlo.tawa.core.ui.platform.rememberSavePicker
import hu.repassylaszlo.tawa.core.ui.platform.tawaViewModel
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import java.time.LocalDate

private const val BACKUP_JSON_MIME_TYPE = "application/json"

@Composable
fun DataPortabilitySection(viewModel: DataPortabilityViewModel = tawaViewModel()) {
    var pendingImport by remember { mutableStateOf<PickedFile?>(null) }
    var restores by rememberSaveable { mutableStateOf(false) }
    val result by viewModel.result.collectAsState()
    val safetyCopy by viewModel.safetyCopy.collectAsState()
    var exportsMarkdown by rememberSaveable { mutableStateOf(false) }

    val pickExport = rememberSavePicker(BACKUP_JSON_MIME_TYPE, viewModel::export)
    val pickImport = rememberOpenPicker(BACKUP_JSON_MIME_TYPE) { pendingImport = it }

    DataPortabilitySectionContent(
        result = result,
        onExport = { pickExport(viewModel.suggestedFileName()) },
        onExportMarkdown = { exportsMarkdown = true },
        onImport = pickImport,
        onUndoImport = viewModel::undoImport,
        onDismissResult = viewModel::dismissResult,
        more = {
            safetyCopy?.let { copy -> RestoreRow(copy.savedAt.toLocalDate(), onClick = { restores = true }) }
            AutoBackupRow()
        },
    )

    MarkdownExport(open = exportsMarkdown, onClose = { exportsMarkdown = false })

    pendingImport?.let { file ->
        ImportConfirmDialog(
            body = stringResource(Str.portability_import_confirm_body),
            onConfirm = {
                viewModel.confirmImport(file)
                pendingImport = null
            },
            onDismiss = { pendingImport = null },
        )
    }
    if (restores) {
        ImportConfirmDialog(
            body = stringResource(Str.portability_restore_confirm_body),
            onConfirm = {
                safetyCopy?.let { viewModel.confirmImport(it.file) }
                restores = false
            },
            onDismiss = { restores = false },
        )
    }
}

/** Brings back what an import replaced, the next day too. */
@Composable
private fun RestoreRow(savedOn: LocalDate, onClick: () -> Unit) {
    SettingsNavigationRow(
        title = stringResource(Str.portability_restore_action),
        subtitle = stringResource(Str.portability_restore_supporting, longDate(savedOn)),
        onClick = onClick,
    )
    SettingsRowDivider()
}

/**
 * Presentational half of [DataPortabilitySection]: the three actions, the rows in [more], and how the last action
 * ended.
 */
@Suppress("LongParameterList")
@Composable
fun DataPortabilitySectionContent(
    result: PortabilityResult,
    onExport: () -> Unit,
    onExportMarkdown: () -> Unit,
    onImport: () -> Unit,
    onUndoImport: () -> Unit,
    onDismissResult: () -> Unit,
    more: @Composable () -> Unit = {},
) {
    Column {
        SectionHeader(stringResource(Str.portability_section_title))
        SettingsNavigationRow(
            title = stringResource(Str.markdown_export_title),
            subtitle = stringResource(Str.markdown_export_supporting),
            onClick = onExportMarkdown,
        )
        SettingsRowDivider()
        SettingsNavigationRow(title = stringResource(Str.portability_export_action), onClick = onExport)
        SettingsRowDivider()
        SettingsNavigationRow(title = stringResource(Str.portability_import_action), onClick = onImport)
        SettingsRowDivider()
        more()
        Column(modifier = Modifier.padding(horizontal = Spacing.lg)) {
            PortabilityResultMessage(result, onUndoImport = onUndoImport, onDismiss = onDismissResult)
        }
    }
}

/** Says how the last export or import ended; `internal` for its own test. */
@Composable
fun PortabilityResultMessage(result: PortabilityResult, onUndoImport: () -> Unit, onDismiss: () -> Unit) {
    val message = when (result) {
        PortabilityResult.Idle -> return
        PortabilityResult.Exported -> stringResource(Str.portability_export_success)
        PortabilityResult.ExportFailed -> stringResource(Str.portability_export_failed)
        PortabilityResult.Imported -> stringResource(Str.portability_import_success)
        PortabilityResult.ImportUndone -> stringResource(Str.portability_import_undone)
        PortabilityResult.UndoFailed -> stringResource(Str.portability_import_undo_failed)
        is PortabilityResult.ImportFailed -> importFailureMessage(result.failure)
    }
    val failed = result == PortabilityResult.ExportFailed || result == PortabilityResult.UndoFailed ||
        result is PortabilityResult.ImportFailed
    Text(
        message,
        modifier = Modifier.padding(top = Spacing.md),
        style = MaterialTheme.typography.bodyMedium,
        color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Row {
        if (result.canUndo) {
            TextButton(onClick = onUndoImport) { Text(stringResource(Str.portability_import_undo)) }
        }
        TextButton(onClick = onDismiss) { Text(stringResource(Str.action_dismiss)) }
    }
}

/** What to tell the user about [failure]. */
@Composable
fun importFailureMessage(failure: ImportFailure): String = when (failure) {
    ImportFailure.UnreadableFile -> stringResource(Str.portability_import_error_unreadable_file)
    ImportFailure.MalformedFile -> stringResource(Str.portability_import_error_malformed_file)
    is ImportFailure.UnsupportedVersion ->
        stringResource(Str.portability_import_error_unsupported_version, failure.fileVersion)
    ImportFailure.NoSafetyCopy -> stringResource(Str.portability_import_error_no_safety_copy)
}

/** Import replaces everything, so it is confirmed first. */
@Composable
private fun ImportConfirmDialog(body: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Str.portability_import_confirm_title)) },
        text = { Text(body) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    stringResource(Str.portability_import_confirm_action),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Str.action_cancel)) }
        },
    )
}
