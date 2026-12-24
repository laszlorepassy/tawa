package hu.repassylaszlo.tawa.portability

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import hu.repassylaszlo.tawa.core.ui.appLocale
import hu.repassylaszlo.tawa.core.ui.component.SettingsNavigationRow
import hu.repassylaszlo.tawa.core.ui.component.SettingsRowDivider
import hu.repassylaszlo.tawa.core.ui.platform.rememberFolderPicker
import hu.repassylaszlo.tawa.core.ui.platform.tawaViewModel
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** The weekly backup in Settings: a tap picks the folder, and once it has one, offers to change it or turn it off. */
@Composable
fun AutoBackupRow(viewModel: AutoBackupViewModel = tawaViewModel()) {
    val state by viewModel.state.collectAsState(AutoBackupState())
    var isOpen by rememberSaveable { mutableStateOf(false) }
    val pickFolder = rememberFolderPicker(viewModel::choose)

    AutoBackupRowContent(state, onClick = { if (state.folderName == null) pickFolder() else isOpen = true })
    if (isOpen) {
        AutoBackupDialog(
            onChange = {
                isOpen = false
                pickFolder()
            },
            onTurnOff = {
                isOpen = false
                viewModel.turnOff()
            },
            onDismiss = { isOpen = false },
        )
    }
}

@Composable
fun AutoBackupRowContent(state: AutoBackupState, onClick: () -> Unit) {
    val folder = state.folderName
    val savedOn = state.savedOn
    SettingsNavigationRow(
        title = stringResource(Str.auto_backup_title),
        subtitle = when {
            folder == null -> stringResource(Str.auto_backup_off)
            state.failed -> stringResource(Str.auto_backup_failed, folder)
            savedOn == null -> stringResource(Str.auto_backup_none_yet, folder)
            else -> stringResource(Str.auto_backup_last, folder, longDate(savedOn))
        },
        onClick = onClick,
    )
    SettingsRowDivider()
}

@Composable
internal fun longDate(date: LocalDate): String =
    DateTimeFormatter.ofPattern(stringResource(Str.date_pattern_long), appLocale()).format(date)

@Composable
private fun AutoBackupDialog(onChange: () -> Unit, onTurnOff: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Str.auto_backup_title)) },
        text = { Text(stringResource(Str.auto_backup_body, KEPT_BACKUPS)) },
        confirmButton = {
            TextButton(onClick = onChange) { Text(stringResource(Str.auto_backup_change)) }
        },
        dismissButton = {
            TextButton(onClick = onTurnOff) { Text(stringResource(Str.auto_backup_turn_off)) }
        },
    )
}
