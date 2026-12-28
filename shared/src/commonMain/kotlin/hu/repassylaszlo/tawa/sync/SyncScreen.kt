package hu.repassylaszlo.tawa.sync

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
import hu.repassylaszlo.tawa.core.ui.appLocale
import hu.repassylaszlo.tawa.core.ui.component.MenuPage
import hu.repassylaszlo.tawa.core.ui.component.SettingsNavigationRow
import hu.repassylaszlo.tawa.core.ui.component.SettingsRowDivider
import hu.repassylaszlo.tawa.core.ui.platform.rememberMessageBar
import hu.repassylaszlo.tawa.core.ui.platform.tawaViewModel
import hu.repassylaszlo.tawa.core.ui.rememberTimeOfDayFormat
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.currentTexts
import hu.repassylaszlo.tawa.core.ui.text.localizedDateFormat
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import kotlinx.datetime.TimeZone

private enum class SyncDialog { CODE, ENTER, DISCONNECT, LOG }

/**
 * [scan] is a row that reads the code of another device with the camera, where there is one. With [entersCode] the page
 * begins with the field for that code.
 */
@Composable
fun SyncScreen(
    scan: @Composable (onCode: (String) -> Unit) -> Unit,
    entersCode: Boolean = false,
    viewModel: SyncViewModel = tawaViewModel(),
) {
    val pairing by viewModel.pairing.collectAsStateWithLifecycle()
    val status by viewModel.status.collectAsStateWithLifecycle()
    val log by viewModel.log.collectAsStateWithLifecycle()
    val showMessage = rememberMessageBar()
    val texts = currentTexts()
    var dialog by rememberSaveable { mutableStateOf(SyncDialog.ENTER.takeIf { entersCode }) }
    val isPaired = pairing?.isConfirmed == true
    val accept = { code: String -> viewModel.accept(code) { showMessage(texts.get(it.message)) } }
    MenuPage(stringResource(Str.sync_title)) {
        if (isPaired) StatusText(status, lastSync(log, viewModel.zone))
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
        // Also for a device that could not join: that is in the log too.
        if (isPaired || log.isNotEmpty()) LogRow(onClick = { dialog = SyncDialog.LOG })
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
        SyncDialog.LOG -> SyncLogDialog(log, viewModel.zone, onClear = viewModel::clearLog, onDismiss = close)
        null -> Unit
    }
}

private val JoinResult.message: Str
    get() = when (this) {
        JoinResult.JOINED -> Str.sync_joined
        JoinResult.NOT_A_CODE -> Str.sync_not_code
        JoinResult.NO_ANSWER -> Str.sync_no_answer
    }

@Composable
private fun LogRow(onClick: () -> Unit) {
    SettingsNavigationRow(
        title = stringResource(Str.sync_log_title),
        subtitle = stringResource(Str.sync_log_supporting),
        onClick = onClick,
    )
    SettingsRowDivider()
}

@Composable
private fun StatusText(status: SyncStatus, lastSync: String?) {
    val text = when (status) {
        SyncStatus.OFFLINE -> stringResource(Str.sync_status_offline)
        SyncStatus.WAITING -> stringResource(Str.sync_status_waiting)
        SyncStatus.CONNECTED -> stringResource(Str.sync_status_connected)
        SyncStatus.OTHER_VERSION -> stringResource(Str.sync_status_other_version)
    }
    val last = lastSync?.let { stringResource(Str.sync_status_last, it) }
    Text(
        listOfNotNull(text, last).joinToString("\n"),
        modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.md),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** When the records last matched those of another device or of the relay, as far as the log goes back. */
@Composable
private fun lastSync(log: List<SyncLogEntry>, zone: TimeZone): String? {
    val dates = localizedDateFormat("MMMd", appLocale())
    val times = rememberTimeOfDayFormat()
    val at = log.lastOrNull { it.kind == SyncLogKind.IN_SYNC || it.kind == SyncLogKind.STORED }?.at(zone)
    return at?.let { "${dates.format(it.date)} ${times.format(it.time)}" }
}
