package hu.repassylaszlo.tawa.portability

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import hu.repassylaszlo.tawa.core.ui.component.MenuPage
import hu.repassylaszlo.tawa.core.ui.component.SettingsNavigationRow
import hu.repassylaszlo.tawa.core.ui.component.SettingsRowDivider
import hu.repassylaszlo.tawa.core.ui.platform.rememberSavePicker
import hu.repassylaszlo.tawa.core.ui.platform.tawaViewModel
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing

/** Every kind of export, what brings one back, and the weekly backup. */
@Composable
fun BackupRoute(
    viewModel: DataPortabilityViewModel = tawaViewModel(),
    showsAutoBackup: Boolean = true,
) {
    val result by viewModel.result.collectAsState()
    var exportsMarkdown by rememberSaveable { mutableStateOf(false) }
    val pickBackup = rememberSavePicker(BACKUP_JSON_MIME_TYPE, viewModel::export)
    BackupScreen(
        result = result.takeIf { it.isOfExport } ?: PortabilityResult.Idle,
        onExportMarkdown = { exportsMarkdown = true },
        onExportBackup = { pickBackup(viewModel.suggestedFileName()) },
        onDismissResult = viewModel::dismissResult,
        restore = { DataPortabilitySection(showsAutoBackup = showsAutoBackup) },
    )
    MarkdownExport(open = exportsMarkdown, onClose = { exportsMarkdown = false })
}

/** Presentational half of [BackupRoute]. */
@Composable
fun BackupScreen(
    result: PortabilityResult,
    onExportMarkdown: () -> Unit,
    onExportBackup: () -> Unit,
    onDismissResult: () -> Unit,
    restore: @Composable () -> Unit = {},
) = MenuPage(stringResource(Str.export_title)) {
    SettingsNavigationRow(
        title = stringResource(Str.markdown_export_title),
        subtitle = stringResource(Str.markdown_export_supporting),
        onClick = onExportMarkdown,
    )
    SettingsRowDivider()
    SettingsNavigationRow(
        title = stringResource(Str.portability_export_action),
        subtitle = stringResource(Str.portability_export_supporting),
        onClick = onExportBackup,
    )
    SettingsRowDivider()
    Column(Modifier.padding(horizontal = Spacing.lg)) {
        PortabilityResultMessage(result, onUndoImport = {}, onDismiss = onDismissResult)
    }
    restore()
}
