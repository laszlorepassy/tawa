package hu.repassylaszlo.tawa.farewell

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import hu.repassylaszlo.tawa.core.ui.component.CARDS_MAX_WIDTH
import hu.repassylaszlo.tawa.core.ui.component.CardPage
import hu.repassylaszlo.tawa.core.ui.component.PageCard
import hu.repassylaszlo.tawa.core.ui.component.PrimaryPillButton
import hu.repassylaszlo.tawa.core.ui.platform.rememberSavePicker
import hu.repassylaszlo.tawa.core.ui.platform.tawaViewModel
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import hu.repassylaszlo.tawa.portability.BACKUP_JSON_MIME_TYPE
import hu.repassylaszlo.tawa.portability.DataPortabilityViewModel
import hu.repassylaszlo.tawa.portability.PortabilityResult
import hu.repassylaszlo.tawa.portability.PortabilityResultMessage

/**
 * What the last native version says in place of the app: how to be moved to the web, and how this copy is removed.
 * [warning]: what is lost with the app. [uninstall]: what removes it, or `null` for a portable copy, which the page
 * tells to delete by hand. [confirms]: whether the owner is asked first, as the removal cannot be undone.
 */
class Farewell(
    val warning: Str,
    val uninstall: (() -> Unit)?,
    val confirms: Boolean = false,
)

/** The page of the last native version, which is shown until [onLater]. It has the export of [BackupRoute] too. */
@Composable
fun FarewellRoute(
    farewell: Farewell,
    onLater: () -> Unit,
    viewModel: DataPortabilityViewModel = tawaViewModel(),
) {
    val result by viewModel.result.collectAsState()
    val pickBackup = rememberSavePicker(BACKUP_JSON_MIME_TYPE, viewModel::export)
    FarewellScreen(
        farewell = farewell,
        result = result.takeIf { it.isOfExport } ?: PortabilityResult.Idle,
        onExport = { pickBackup(viewModel.suggestedFileName()) },
        onDismissResult = viewModel::dismissResult,
        onLater = onLater,
    )
}

/**
 * Presentational half of [FarewellRoute]. The removal is never tied to the export: it is always enabled. Where no
 * export has succeeded on this page, it first asks whether to save; where [Farewell.confirms] says so, it asks again.
 */
@Composable
fun FarewellScreen(
    farewell: Farewell,
    result: PortabilityResult,
    onExport: () -> Unit,
    onDismissResult: () -> Unit,
    onLater: () -> Unit,
) {
    var confirming by rememberSaveable { mutableStateOf(false) }
    var asksToSaveFirst by rememberSaveable { mutableStateOf(false) }
    // Kept after the message of the export is closed, so that the page still knows the data was saved.
    var isSaved by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(result) {
        if (result == PortabilityResult.Exported) isSaved = true
    }
    val uninstall = farewell.uninstall
    CardPage {
        FarewellText(
            stringResource(Str.farewell_title),
            MaterialTheme.typography.headlineSmall,
            Modifier.semantics { heading() },
        )
        // Selectable, so that the address of the web app can be copied.
        SelectionContainer {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.lg),
            ) {
                FarewellText(stringResource(Str.farewell_body), MaterialTheme.typography.bodyLarge)
                PageCard {
                    listOf(
                        Str.farewell_step_export,
                        Str.farewell_step_open,
                        Str.farewell_step_import,
                        Str.farewell_step_signal,
                        Str.farewell_step_check,
                    ).forEach { step ->
                        FarewellText(
                            stringResource(step),
                            MaterialTheme.typography.bodyLarge,
                            Modifier.fillMaxWidth(),
                            align = TextAlign.Start,
                        )
                    }
                }
            }
        }
        PrimaryPillButton(
            stringResource(Str.portability_export_action),
            onClick = onExport,
            modifier = Modifier.widthIn(max = CARDS_MAX_WIDTH),
        )
        PortabilityResultMessage(result, onUndoImport = {}, onDismiss = onDismissResult)
        FarewellText(
            stringResource(Str.farewell_many),
            MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FarewellText(
            stringResource(Str.farewell_notes),
            MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FarewellText(stringResource(farewell.warning), MaterialTheme.typography.bodyMedium)
        if (uninstall == null) {
            FarewellText(
                stringResource(Str.farewell_manual),
                MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            OutlinedButton(onClick = {
                when {
                    !isSaved -> asksToSaveFirst = true
                    farewell.confirms -> confirming = true
                    else -> uninstall()
                }
            }) {
                Text(stringResource(Str.farewell_uninstall), color = MaterialTheme.colorScheme.error)
            }
        }
        TextButton(onClick = onLater) { Text(stringResource(Str.farewell_later)) }
    }
    if (asksToSaveFirst && uninstall != null) {
        AlertDialog(
            onDismissRequest = { asksToSaveFirst = false },
            title = { Text(stringResource(Str.farewell_uninstall)) },
            text = { Text(stringResource(farewell.warning)) },
            confirmButton = {
                TextButton(onClick = {
                    asksToSaveFirst = false
                    onExport()
                }) { Text(stringResource(Str.farewell_save_first)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    asksToSaveFirst = false
                    uninstall()
                }) { Text(stringResource(Str.farewell_anyway)) }
            },
        )
    }
    if (confirming && uninstall != null) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text(stringResource(Str.farewell_uninstall)) },
            text = { Text(stringResource(farewell.warning)) },
            confirmButton = {
                TextButton(onClick = {
                    confirming = false
                    uninstall()
                }) { Text(stringResource(Str.action_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { confirming = false }) { Text(stringResource(Str.action_cancel)) }
            },
        )
    }
}

@Composable
private fun FarewellText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface,
    align: TextAlign = TextAlign.Center,
) = Text(
    text,
    modifier.widthIn(max = CARDS_MAX_WIDTH),
    color = color,
    textAlign = align,
    style = style,
)
