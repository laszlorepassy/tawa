package hu.repassylaszlo.tawa.sync

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import hu.repassylaszlo.tawa.core.ui.component.SettingsHeader
import hu.repassylaszlo.tawa.core.ui.component.SettingsNavigationRow
import hu.repassylaszlo.tawa.core.ui.component.SettingsRowDivider
import hu.repassylaszlo.tawa.core.ui.platform.rememberMessageBar
import hu.repassylaszlo.tawa.core.ui.platform.tawaViewModel
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.currentTexts
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing

private enum class SyncDialog { CODE, ENTER, DISCONNECT }

/**
 * The Sync section of Settings; there is none in a build without a relay. [scan] is a row that reads the code of
 * another device with the camera, where there is one.
 */
@Composable
fun SyncSection(
    viewModel: SyncViewModel = tawaViewModel(),
    scan: @Composable (onCode: (String) -> Unit) -> Unit = {},
) {
    if (!viewModel.isAvailable) return
    val pairing by viewModel.pairing.collectAsStateWithLifecycle()
    val status by viewModel.status.collectAsStateWithLifecycle()
    val showMessage = rememberMessageBar()
    val texts = currentTexts()
    var dialog by rememberSaveable { mutableStateOf<SyncDialog?>(null) }
    val isPaired = pairing?.isConfirmed == true
    val accept = { code: String ->
        viewModel.accept(code) { result ->
            when (result) {
                JoinResult.JOINED -> showMessage(texts.get(Str.sync_joined))
                JoinResult.NOT_A_CODE -> showMessage(texts.get(Str.sync_not_code))
                JoinResult.NO_ANSWER -> showMessage(texts.get(Str.sync_no_answer))
            }
        }
    }
    Column {
        SettingsHeader(stringResource(Str.sync_section_title))
        if (isPaired) StatusText(status)
        SettingsNavigationRow(
            title = stringResource(Str.sync_show_code),
            subtitle = stringResource(Str.sync_show_code_supporting),
            onClick = { if (isPaired) dialog = SyncDialog.CODE else viewModel.offer() },
        )
        SettingsRowDivider()
        scan(accept)
        SettingsNavigationRow(
            title = stringResource(Str.sync_enter_code),
            subtitle = stringResource(Str.sync_enter_code_supporting),
            onClick = { dialog = SyncDialog.ENTER },
        )
        SettingsRowDivider()
        if (isPaired) {
            SettingsNavigationRow(stringResource(Str.sync_disconnect), onClick = { dialog = SyncDialog.DISCONNECT })
            SettingsRowDivider()
        }
    }

    // A new code goes away by itself when a device has joined with it.
    pairing?.takeIf { !it.isConfirmed }?.let { CodeDialog(it.code, onDismiss = viewModel::withdraw, isWaiting = true) }
    val close = { dialog = null }
    when (dialog) {
        SyncDialog.CODE -> pairing?.takeIf { it.isConfirmed }?.let { CodeDialog(it.code, close) }
        SyncDialog.ENTER -> EnterCodeDialog(
            onConfirm = {
                close()
                accept(it)
            },
            onDismiss = close,
        )
        SyncDialog.DISCONNECT -> DisconnectDialog(
            onConfirm = {
                close()
                viewModel.unpair()
            },
            onDismiss = close,
        )
        null -> Unit
    }
}

@Composable
private fun StatusText(status: SyncStatus) {
    val text = when (status) {
        SyncStatus.OFFLINE -> stringResource(Str.sync_status_offline)
        SyncStatus.WAITING -> stringResource(Str.sync_status_waiting)
        SyncStatus.CONNECTED -> stringResource(Str.sync_status_connected)
        SyncStatus.OTHER_VERSION -> stringResource(Str.sync_status_other_version)
    }
    Text(
        text,
        modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.md),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
