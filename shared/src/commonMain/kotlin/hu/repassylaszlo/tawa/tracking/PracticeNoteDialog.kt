package hu.repassylaszlo.tawa.tracking

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource

/** How tall every field for a note is while it is empty. */
internal const val NOTE_MIN_LINES = 3

/** After a "Yes": what was practised, if the owner wants to add it. */
@Composable
fun PracticeNoteDialog(practiceName: String, initial: String?, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf(initial.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(practiceName) },
        text = { PracticeNoteField(text, onText = { text = it }) },
        confirmButton = { TextButton(onClick = { onSave(text) }) { Text(stringResource(Str.mala_count_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Str.practice_note_skip)) } },
    )
}

/** The same after the "Done" of a practice, in the list or on its page. */
@Composable
internal fun FinishedNoteDialog(viewModel: PracticesTodayViewModel) {
    val finished by viewModel.finished.collectAsState()
    finished?.let {
        PracticeNoteDialog(it.practiceName, it.note.text, viewModel::closeFinished) { viewModel.closeFinished(null) }
    }
}

@Composable
internal fun PracticeNoteField(text: String, onText: (String) -> Unit) {
    OutlinedTextField(
        value = text,
        onValueChange = onText,
        label = { Text(stringResource(Str.practice_note_title)) },
        minLines = NOTE_MIN_LINES,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = Modifier.fillMaxWidth(),
    )
}
