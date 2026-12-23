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
import hu.repassylaszlo.tawa.core.ui.appLocale
import hu.repassylaszlo.tawa.core.ui.component.DayPicker
import hu.repassylaszlo.tawa.core.ui.component.SettingsNavigationRow
import hu.repassylaszlo.tawa.core.ui.text.Plural
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.pluralStringResource
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.PracticePalette
import hu.repassylaszlo.tawa.practice.DeletePracticeDialog
import hu.repassylaszlo.tawa.practice.PracticeColorPicker
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** What the Mantras screen is asking in a dialog. */
sealed interface MantraQuestion {
    data class Add(val mantra: MantraStats) : MantraQuestion
    data class SetTotal(val mantra: MantraStats) : MantraQuestion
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
        is MantraQuestion.Add -> AddMalasDialog(
            question.mantra,
            onConfirm = { date, malas ->
                onClose()
                actions.onAdd(question.mantra.practiceId, date, malas)
            },
            onDismiss = onClose,
        )

        is MantraQuestion.SetTotal -> MalaTotalDialog(
            question.mantra.name,
            question.mantra.total,
            onConfirm = {
                onClose()
                actions.onSetTotal(question.mantra.practiceId, it)
            },
            onDismiss = onClose,
        )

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

/** Asks how many malas to add, and to which day: today, unless another is chosen. */
@Composable
private fun AddMalasDialog(mantra: MantraStats, onConfirm: (LocalDate, Int) -> Unit, onDismiss: () -> Unit) {
    var chosen by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    val date = chosen ?: mantra.lastDay
    val dates = DateTimeFormatter.ofPattern(stringResource(Str.date_pattern_long), appLocale())
    MalaCountDialog(mantra.name, initial = null, onConfirm = { onConfirm(date, it) }, onDismiss = onDismiss) {
        SettingsNavigationRow(
            title = stringResource(Str.mala_count_day),
            subtitle = dates.format(date),
            onClick = { choosing = true },
        )
    }
    if (choosing) {
        DayPicker(
            initial = date,
            lastDay = mantra.lastDay,
            onPick = {
                chosen = it
                choosing = false
            },
            onDismiss = { choosing = false },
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
