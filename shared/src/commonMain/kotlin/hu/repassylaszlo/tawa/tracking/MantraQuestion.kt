package hu.repassylaszlo.tawa.tracking

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import hu.repassylaszlo.tawa.core.ui.text.Plural
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.pluralStringResource
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.PracticePalette
import hu.repassylaszlo.tawa.practice.DeletePracticeDialog
import hu.repassylaszlo.tawa.practice.PracticeColorPicker

/** What the Mantras screen is asking in a dialog. */
sealed interface MantraQuestion {
    data class Change(val mantra: MantraStats) : MantraQuestion
    data class Delete(val mantra: MantraStats) : MantraQuestion
    data object New : MantraQuestion
}

@Composable
fun MantraQuestionDialog(
    question: MantraQuestion,
    mantras: List<MantraStats>,
    actions: MantraActions,
    onClose: () -> Unit,
) {
    when (question) {
        is MantraQuestion.Change -> {
            // As it is now: malas can arrive from another device while the dialog is open.
            val mantra = mantras.find { it.practiceId == question.mantra.practiceId } ?: question.mantra
            ChangeMalasDialog(
                mantra,
                onConfirm = { date, malas ->
                    onClose()
                    if (malas != mantra.malasOn(date)) actions.onSetDay(mantra.practiceId, date, malas)
                },
                onDismiss = onClose,
            )
        }

        is MantraQuestion.Delete -> {
            val total = question.mantra.total
            val malas = pluralStringResource(Plural.mantras_malas, total, rememberNumberFormat().format(total))
            DeletePracticeDialog(
                practiceName = question.mantra.name,
                body = stringResource(Str.mantras_delete_body, malas),
                onConfirm = {
                    onClose()
                    actions.onDelete(question.mantra.practiceId)
                },
                onDismiss = onClose,
            )
        }

        MantraQuestion.New -> NewMantraDialog(
            firstColor = unusedColor(mantras),
            onConfirm = { name, color ->
                onClose()
                actions.onCreate(name, color)
            },
            onDismiss = onClose,
        )
    }
}

/** The first colour of the palette that no mantra has yet. */
private fun unusedColor(mantras: List<MantraStats>): Int {
    val used = mantras.map { it.colorArgb }.toSet()
    return PracticePalette.ARGB.firstOrNull { it !in used } ?: PracticePalette.DEFAULT
}

@Composable
private fun NewMantraDialog(firstColor: Int, onConfirm: (String, Int) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var color by rememberSaveable { mutableIntStateOf(firstColor) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Str.mantras_new)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(Str.practice_editor_name_label)) },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                PracticeColorPicker(selected = color, onColorChange = { color = it })
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(name.trim(), color) }, enabled = name.isNotBlank()) {
                Text(stringResource(Str.mala_count_save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Str.action_cancel)) } },
    )
}
