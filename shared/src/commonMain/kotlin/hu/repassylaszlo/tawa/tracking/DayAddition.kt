package hu.repassylaszlo.tawa.tracking

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import hu.repassylaszlo.tawa.core.ui.platform.tawaViewModel
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import hu.repassylaszlo.tawa.domain.model.Practice
import hu.repassylaszlo.tawa.domain.model.PracticeType
import hu.repassylaszlo.tawa.practice.NumberStepper
import hu.repassylaszlo.tawa.practice.PracticeListViewModel
import java.time.LocalDate

/** Asks which practice was done on [date], then for its minutes, malas or number of times, and for a note. */
@Composable
internal fun DayAdditionDialog(
    date: LocalDate,
    onDismiss: () -> Unit,
    viewModel: PracticeListViewModel = tawaViewModel(),
    onAdd: (Practice, Int, String) -> Unit,
) {
    val state by viewModel.uiState.collectAsState()
    var chosen by remember { mutableStateOf<Practice?>(null) }
    if (!state.isLoaded) return
    val practice = chosen
    val practices = state.items.map { it.practice }.filterNot { it.archived }
    when {
        practice != null -> AmountDialog(practice, date, onDismiss) { amount, note -> onAdd(practice, amount, note) }
        practices.isEmpty() -> AlertDialog(
            onDismissRequest = onDismiss,
            text = { Text(stringResource(Str.stats_no_practice)) },
            confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(Str.action_ok)) } },
        )
        else -> PracticeChoiceDialog(stringResource(Str.stats_choose_practice), practices, onDismiss) { chosen = it }
    }
}

@Composable
private fun AmountDialog(practice: Practice, date: LocalDate, onDismiss: () -> Unit, onSave: (Int, String) -> Unit) {
    var text by remember {
        mutableStateOf(
            when (practice.practiceType) {
                PracticeType.TIMED -> practice.timerMinutes.toString()
                PracticeType.COUNT -> ""
                PracticeType.UNTIMED -> "1"
            },
        )
    }
    var note by remember { mutableStateOf("") }
    val amount = when (practice.practiceType) {
        PracticeType.TIMED -> text.toIntOrNull()?.takeIf { it in 1..MAX_SITTING_MINUTES }
        PracticeType.COUNT -> parseMalaCount(text)?.takeIf { it > 0 }
        PracticeType.UNTIMED -> text.toIntOrNull()
    }
    val save: () -> Unit = { amount?.let { onSave(it, note) } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(practice.name) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(Spacing.md)) {
                Text(rememberDateNames("yMMMMEEEEd")(date))
                when (practice.practiceType) {
                    PracticeType.TIMED -> MinutesField(null, text) { text = it }
                    PracticeType.COUNT -> MalaCountField(text, onText = { text = it }, onDone = save)
                    PracticeType.UNTIMED -> NumberStepper(
                        label = stringResource(Str.stats_times_done),
                        value = text.toInt(),
                        onValueChange = { text = it.toString() },
                        range = 1..MAX_TIMES,
                    )
                }
                PracticeNoteField(note) { note = it }
            }
        },
        confirmButton = {
            TextButton(onClick = save, enabled = amount != null) { Text(stringResource(Str.mala_count_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Str.action_cancel)) } },
    )
}
