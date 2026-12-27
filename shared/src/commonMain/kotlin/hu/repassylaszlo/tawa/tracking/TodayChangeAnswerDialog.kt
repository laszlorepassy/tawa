package hu.repassylaszlo.tawa.tracking

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.domain.model.EntryStatus

/** Answers a reminder time or changes its answer; [onChangeMinutes] is `null` where there is no length to change. */
@Suppress("LongParameterList")
@Composable
fun ChangeAnswerDialog(
    practiceName: String,
    current: EntryStatus,
    showNotAnsweredOption: Boolean,
    onSelect: (InAppEntryStatus) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
    onChangeMinutes: (() -> Unit)? = null,
    onBegin: (() -> Unit)? = null,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(practiceName) },
        text = {
            Column {
                onBegin?.let {
                    Button(onClick = it, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(Str.today_answer_begin_sentence))
                    }
                }
                ChangeAnswerOption(
                    label = stringResource(Str.today_answer_done_sentence),
                    selected = current == EntryStatus.COMPLETED,
                    onClick = { onSelect(InAppEntryStatus.COMPLETED) },
                )
                ChangeAnswerOption(
                    label = stringResource(Str.today_answer_not_done_sentence),
                    selected = current == EntryStatus.MISSED,
                    onClick = { onSelect(InAppEntryStatus.MISSED) },
                )
                ChangeAnswerOption(
                    label = stringResource(Str.today_answer_later_sentence),
                    selected = current == EntryStatus.SKIPPED,
                    onClick = { onSelect(InAppEntryStatus.SKIPPED) },
                )
                if (showNotAnsweredOption) {
                    // Never `selected`: it is only shown for an answered time.
                    ChangeAnswerOption(
                        label = stringResource(Str.today_answer_not_answered),
                        selected = false,
                        onClick = onClear,
                    )
                }
            }
        },
        confirmButton = {
            onChangeMinutes?.let {
                TextButton(onClick = it) { Text(stringResource(Str.stats_change_minutes)) }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Str.action_cancel)) } },
    )
}

@Composable
private fun ChangeAnswerOption(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label, modifier = Modifier.padding(start = 16.dp))
    }
}
