@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package hu.repassylaszlo.tawa.portability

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
import hu.repassylaszlo.tawa.core.ui.appLocale
import hu.repassylaszlo.tawa.core.ui.component.SettingsNavigationRow
import hu.repassylaszlo.tawa.core.ui.platform.rememberMessageBar
import hu.repassylaszlo.tawa.core.ui.platform.rememberSavePicker
import hu.repassylaszlo.tawa.core.ui.platform.rememberTextSharing
import hu.repassylaszlo.tawa.core.ui.platform.tawaViewModel
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.currentTexts
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private const val MARKDOWN_MIME_TYPE = "text/markdown"
private const val DEFAULT_DAYS_BACK = 29L

/** The export to a journal: the dialog while [open], and the file picker's answer after it has closed. */
@Composable
fun MarkdownExport(
    open: Boolean,
    onClose: () -> Unit,
    viewModel: MarkdownExportViewModel = tawaViewModel(),
) {
    val texts = currentTexts()
    val showMessage = rememberMessageBar()
    val share = rememberTextSharing(stringResource(Str.markdown_export_title))
    val today = viewModel.today()
    var range by rememberSaveable { mutableStateOf(ExportRange(today.minusDays(DEFAULT_DAYS_BACK), today)) }
    val pickFile = rememberSavePicker(MARKDOWN_MIME_TYPE) { file ->
        viewModel.save(file, range) { saved ->
            showMessage(texts.get(if (saved) Str.markdown_export_saved else Str.markdown_export_failed))
        }
    }
    if (open) {
        MarkdownExportDialog(
            range = range,
            today = today,
            onRange = { range = it },
            actions = MarkdownExportActions(
                onSave = {
                    onClose()
                    pickFile(range.fileName)
                },
                onShare = {
                    onClose()
                    viewModel.load(range, share)
                },
                onDismiss = onClose,
            ),
        )
    }
}

class MarkdownExportActions(val onSave: () -> Unit, val onShare: () -> Unit, val onDismiss: () -> Unit)

/** Presentational half of [MarkdownExport]. A day picked past the other end takes that end along. */
@Composable
fun MarkdownExportDialog(
    range: ExportRange,
    today: LocalDate,
    onRange: (ExportRange) -> Unit,
    actions: MarkdownExportActions,
) {
    var picking by rememberSaveable { mutableStateOf<RangeEnd?>(null) }
    val dates = DateTimeFormatter.ofPattern(stringResource(Str.date_pattern_long), appLocale())
    AlertDialog(
        onDismissRequest = actions.onDismiss,
        title = { Text(stringResource(Str.markdown_export_title)) },
        text = {
            Column {
                SettingsNavigationRow(
                    title = stringResource(Str.markdown_export_from),
                    subtitle = dates.format(range.from),
                    onClick = { picking = RangeEnd.FROM },
                )
                SettingsNavigationRow(
                    title = stringResource(Str.markdown_export_to),
                    subtitle = dates.format(range.to),
                    onClick = { picking = RangeEnd.TO },
                )
            }
        },
        confirmButton = {
            TextButton(onClick = actions.onSave) { Text(stringResource(Str.markdown_export_save)) }
        },
        dismissButton = {
            TextButton(onClick = actions.onDismiss) { Text(stringResource(Str.action_cancel)) }
            TextButton(onClick = actions.onShare) { Text(stringResource(Str.markdown_export_share)) }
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

enum class RangeEnd { FROM, TO }

fun ExportRange.with(end: RangeEnd, day: LocalDate): ExportRange = when (end) {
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
                Text(stringResource(Str.action_ok))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Str.action_cancel)) } },
    ) {
        DatePicker(state)
    }
}

/** The picker counts its days in UTC, whatever the phone's zone is. */
private fun dayOf(utcTimeMillis: Long): LocalDate =
    Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate()
