package hu.repassylaszlo.tawa.tracking

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing

/**
 * The one question a mantra practice asks: how many malas. Shown by [hu.repassylaszlo.tawa.reminding.MalaCountActivity]
 * and by the PC for a reminder's "Yes"; Today has [MalaAndNoteDialog].
 */
@Composable
fun MalaCountDialog(practiceName: String, initial: Int?, onConfirm: (Int) -> Unit, onDismiss: () -> Unit) =
    MalaDialog(practiceName, initial, onConfirm, onDismiss)

/** The number of malas and, if the owner wants to add it, what was practised. */
@Composable
fun MalaAndNoteDialog(
    practiceName: String,
    initial: Int?,
    initialNote: String?,
    onConfirm: (Int, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var note by rememberSaveable { mutableStateOf(initialNote.orEmpty()) }
    MalaDialog(practiceName, initial, onConfirm = { onConfirm(it, note) }, onDismiss) { onDone ->
        PracticeNoteField(note, onText = { note = it }, onDone)
    }
}

@Composable
private fun MalaDialog(
    practiceName: String,
    initial: Int?,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit,
    below: @Composable (onDone: () -> Unit) -> Unit = {},
) {
    var text by rememberSaveable { mutableStateOf(initial?.toString().orEmpty()) }
    val malas = parseMalaCount(text)
    val confirm: () -> Unit = { malas?.let(onConfirm) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(practiceName) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                MalaCountField(text, onText = { text = it }, onDone = confirm)
                below(confirm)
            }
        },
        confirmButton = {
            TextButton(onClick = confirm, enabled = malas != null) { Text(stringResource(Str.mala_count_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Str.action_cancel)) } },
    )
}

/** The number of malas being typed, ready for it as soon as it is shown. */
@Composable
fun MalaCountField(text: String, onText: (String) -> Unit, onDone: () -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    OutlinedTextField(
        value = text,
        onValueChange = { typed -> onText(malaDigits(typed)) },
        label = { Text(stringResource(Str.mala_count_label)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = Modifier.focusRequester(focus),
    )
}
