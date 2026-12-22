package hu.repassylaszlo.tawa.portability

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.ui.component.SectionHeader
import hu.repassylaszlo.tawa.core.ui.component.SettingsNavigationRow
import hu.repassylaszlo.tawa.core.ui.component.SettingsRowDivider
import hu.repassylaszlo.tawa.core.ui.theme.Spacing

private const val BACKUP_JSON_MIME_TYPE = "application/json"

@Composable
fun DataPortabilitySection(viewModel: DataPortabilityViewModel = hiltViewModel()) {
    var pendingImportUri by remember { mutableStateOf<Uri?>(null) }
    val result by viewModel.result.collectAsState()
    var exportsMarkdown by rememberSaveable { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(BACKUP_JSON_MIME_TYPE),
    ) { uri -> uri?.let(viewModel::export) }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        pendingImportUri = uri
    }

    DataPortabilitySectionContent(
        result = result,
        onExport = { exportLauncher.launch(viewModel.suggestedFileName()) },
        onExportMarkdown = { exportsMarkdown = true },
        onImport = { importLauncher.launch(arrayOf(BACKUP_JSON_MIME_TYPE)) },
        onUndoImport = viewModel::undoImport,
        onDismissResult = viewModel::dismissResult,
    )

    MarkdownExport(open = exportsMarkdown, onClose = { exportsMarkdown = false })

    pendingImportUri?.let { uri ->
        ImportConfirmDialog(
            onConfirm = {
                viewModel.confirmImport(uri)
                pendingImportUri = null
            },
            onDismiss = { pendingImportUri = null },
        )
    }
}

/** Presentational half of [DataPortabilitySection]: the three actions and how the last one ended. */
@Suppress("LongParameterList")
@Composable
fun DataPortabilitySectionContent(
    result: PortabilityResult,
    onExport: () -> Unit,
    onExportMarkdown: () -> Unit,
    onImport: () -> Unit,
    onUndoImport: () -> Unit,
    onDismissResult: () -> Unit,
) {
    Column {
        SectionHeader(stringResource(R.string.portability_section_title))
        SettingsNavigationRow(
            title = stringResource(R.string.markdown_export_title),
            subtitle = stringResource(R.string.markdown_export_supporting),
            onClick = onExportMarkdown,
        )
        SettingsRowDivider()
        SettingsNavigationRow(title = stringResource(R.string.portability_export_action), onClick = onExport)
        SettingsRowDivider()
        SettingsNavigationRow(title = stringResource(R.string.portability_import_action), onClick = onImport)
        SettingsRowDivider()
        Column(modifier = Modifier.padding(horizontal = Spacing.lg)) {
            PortabilityResultMessage(result, onUndoImport = onUndoImport, onDismiss = onDismissResult)
        }
    }
}

/** Says how the last export or import ended; `internal` for its own test. */
@Composable
internal fun PortabilityResultMessage(result: PortabilityResult, onUndoImport: () -> Unit, onDismiss: () -> Unit) {
    val message = when (result) {
        PortabilityResult.Idle -> return
        PortabilityResult.Exported -> stringResource(R.string.portability_export_success)
        PortabilityResult.ExportFailed -> stringResource(R.string.portability_export_failed)
        PortabilityResult.Imported -> stringResource(R.string.portability_import_success)
        PortabilityResult.ImportUndone -> stringResource(R.string.portability_import_undone)
        is PortabilityResult.ImportFailed -> importFailureMessage(result.failure)
    }
    val failed = result == PortabilityResult.ExportFailed || result is PortabilityResult.ImportFailed
    Text(
        message,
        modifier = Modifier.padding(top = Spacing.md),
        style = MaterialTheme.typography.bodyMedium,
        color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Row {
        if (result == PortabilityResult.Imported) {
            TextButton(onClick = onUndoImport) { Text(stringResource(R.string.portability_import_undo)) }
        }
        TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_dismiss)) }
    }
}

/** What to tell the user about [failure]. */
@Composable
internal fun importFailureMessage(failure: ImportFailure): String = when (failure) {
    ImportFailure.UnreadableFile -> stringResource(R.string.portability_import_error_unreadable_file)
    ImportFailure.MalformedFile -> stringResource(R.string.portability_import_error_malformed_file)
    is ImportFailure.UnsupportedVersion ->
        stringResource(R.string.portability_import_error_unsupported_version, failure.fileVersion)
}

/** Import replaces everything, so it is confirmed first. */
@Composable
private fun ImportConfirmDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.portability_import_confirm_title)) },
        text = { Text(stringResource(R.string.portability_import_confirm_body)) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    stringResource(R.string.portability_import_confirm_action),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}
