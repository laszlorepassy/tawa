package hu.repassylaszlo.tawa.sync

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import hu.repassylaszlo.tawa.core.ui.appLocale
import hu.repassylaszlo.tawa.core.ui.platform.rememberTextCopying
import hu.repassylaszlo.tawa.core.ui.rememberTimeOfDayFormat
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.currentTexts
import hu.repassylaszlo.tawa.core.ui.text.localizedDateFormat
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import hu.repassylaszlo.tawa.domain.at
import kotlin.time.Instant
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone

/** The newest first; the copy of it, which can be sent to others, goes the other way, as logs do. */
@Composable
internal fun SyncLogDialog(entries: List<SyncLogEntry>, zone: TimeZone, onClear: () -> Unit, onDismiss: () -> Unit) {
    val texts = currentTexts()
    val copy = rememberTextCopying(stringResource(Str.sync_log_copied))
    val dates = localizedDateFormat("MMMd", appLocale())
    val times = rememberTimeOfDayFormat()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Str.sync_log_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                if (entries.isEmpty()) Text(stringResource(Str.sync_log_empty))
                entries.asReversed().forEach { entry ->
                    val at = entry.at(zone)
                    Column {
                        Text(
                            "${dates.format(at.date)} ${times.format(at.time)}${entry.repeats()}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(texts.get(entry.kind.text), style = MaterialTheme.typography.bodyMedium)
                        if (entry.detail.isNotEmpty()) {
                            Text(
                                entry.detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(Str.timer_close)) } },
        dismissButton = {
            Row {
                TextButton(onClick = onClear, enabled = entries.isNotEmpty()) {
                    Text(stringResource(Str.sync_log_clear))
                }
                TextButton(
                    onClick = {
                        copy(
                            entries.joinToString("\n") {
                                val detail = if (it.detail.isEmpty()) "" else " (${it.detail})"
                                "${it.at(zone)} ${texts.get(it.kind.text)}$detail${it.repeats()}"
                            },
                        )
                    },
                    enabled = entries.isNotEmpty(),
                ) {
                    Text(stringResource(Str.sync_log_copy))
                }
            }
        },
    )
}

internal fun SyncLogEntry.at(zone: TimeZone): LocalDateTime = Instant.fromEpochMilliseconds(time).at(zone)

private fun SyncLogEntry.repeats(): String = if (count > 1) " · $count×" else ""

private val SyncLogKind.text: Str
    get() = when (this) {
        SyncLogKind.SERVER_REACHED -> Str.sync_log_server_reached
        SyncLogKind.NO_SERVER -> Str.sync_log_no_server
        SyncLogKind.LOST -> Str.sync_log_lost
        SyncLogKind.PEER_HERE -> Str.sync_log_peer_here
        SyncLogKind.PEER_GONE -> Str.sync_log_peer_gone
        SyncLogKind.IN_SYNC -> Str.sync_log_in_sync
        SyncLogKind.STORED -> Str.sync_log_stored
        SyncLogKind.UNREADABLE -> Str.sync_log_unreadable
        SyncLogKind.OTHER_VERSION -> Str.sync_log_other_version
        SyncLogKind.NO_ANSWER -> Str.sync_log_no_answer
        SyncLogKind.FAILED -> Str.sync_log_failed
    }
