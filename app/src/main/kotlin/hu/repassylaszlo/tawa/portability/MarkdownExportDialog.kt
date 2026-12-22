@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package hu.repassylaszlo.tawa.portability

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.ui.appLocale
import hu.repassylaszlo.tawa.core.ui.component.SettingsNavigationRow
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private const val MARKDOWN_MIME_TYPE = "text/markdown"
private const val DEFAULT_DAYS_BACK = 29L

/** The export to a journal: the dialog while [open], and the file picker's answer after it has closed. */
@Composable
internal fun MarkdownExport(
    open: Boolean,
    onClose: () -> Unit,
    viewModel: MarkdownExportViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val today = viewModel.today()
    var range by rememberSaveable { mutableStateOf(ExportRange(today.minusDays(DEFAULT_DAYS_BACK), today)) }
    val fileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(MARKDOWN_MIME_TYPE),
    ) { uri ->
        uri?.let { viewModel.save(it, range) { saved -> showResult(context, saved) } }
    }
    if (open) {
        MarkdownExportDialog(
            range = range,
            today = today,
            onRange = { range = it },
            actions = MarkdownExportActions(
                onSave = {
                    onClose()
                    fileLauncher.launch(range.fileName)
                },
                onShare = {
                    onClose()
                    viewModel.load(range) { share(context, it) }
                },
                onDismiss = onClose,
            ),
        )
    }
}

internal class MarkdownExportActions(val onSave: () -> Unit, val onShare: () -> Unit, val onDismiss: () -> Unit)

/** Presentational half of [MarkdownExport]. A day picked past the other end takes that end along. */
@Composable
internal fun MarkdownExportDialog(
    range: ExportRange,
    today: LocalDate,
    onRange: (ExportRange) -> Unit,
    actions: MarkdownExportActions,
) {
    var picking by rememberSaveable { mutableStateOf<RangeEnd?>(null) }
    val dates = DateTimeFormatter.ofPattern(stringResource(R.string.date_pattern_long), appLocale())
    AlertDialog(
        onDismissRequest = actions.onDismiss,
        title = { Text(stringResource(R.string.markdown_export_title)) },
        text = {
            Column {
                SettingsNavigationRow(
                    title = stringResource(R.string.markdown_export_from),
                    subtitle = dates.format(range.from),
                    onClick = { picking = RangeEnd.FROM },
                )
                SettingsNavigationRow(
                    title = stringResource(R.string.markdown_export_to),
                    subtitle = dates.format(range.to),
                    onClick = { picking = RangeEnd.TO },
                )
            }
        },
        confirmButton = {
            TextButton(onClick = actions.onSave) { Text(stringResource(R.string.markdown_export_save)) }
        },
        dismissButton = {
            TextButton(onClick = actions.onDismiss) { Text(stringResource(R.string.action_cancel)) }
            TextButton(onClick = actions.onShare) { Text(stringResource(R.string.markdown_export_share)) }
        },
    )
    picking?.let { end ->
        DayPicker(
            initial = if (end == RangeEnd.FROM) range.from else range.to,
            lastDay = today,
            onPick = {
                onRange(range.with(end, it))
                picking = null
            },
            onDismiss = { picking = null },
        )
    }
}

internal enum class RangeEnd { FROM, TO }

internal fun ExportRange.with(end: RangeEnd, day: LocalDate): ExportRange = when (end) {
    RangeEnd.FROM -> ExportRange(day, maxOf(day, to))
    RangeEnd.TO -> ExportRange(minOf(day, from), day)
}

@Composable
private fun DayPicker(initial: LocalDate, lastDay: LocalDate, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = !dayOf(utcTimeMillis).isAfter(lastDay)
            override fun isSelectableYear(year: Int) = year <= lastDay.year
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { state.selectedDateMillis?.let { onPick(dayOf(it)) } }) {
                Text(stringResource(R.string.action_ok))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    ) {
        DatePicker(state)
    }
}

/** The picker counts its days in UTC, whatever the phone's zone is. */
private fun dayOf(utcTimeMillis: Long): LocalDate =
    Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate()

private fun showResult(context: Context, saved: Boolean) {
    val message = if (saved) R.string.markdown_export_saved else R.string.markdown_export_failed
    Toast.makeText(context, message, Toast.LENGTH_LONG).show()
}

private fun share(context: Context, markdown: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, markdown)
    context.startActivity(Intent.createChooser(send, context.getString(R.string.markdown_export_title)))
}
