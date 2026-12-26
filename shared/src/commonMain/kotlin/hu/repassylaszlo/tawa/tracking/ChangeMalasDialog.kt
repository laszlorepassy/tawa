package hu.repassylaszlo.tawa.tracking

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import hu.repassylaszlo.tawa.core.ui.appLocale
import hu.repassylaszlo.tawa.core.ui.component.DayPicker
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.text.Plural
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.datePattern
import hu.repassylaszlo.tawa.core.ui.text.pluralStringResource
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Dimens
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import hu.repassylaszlo.tawa.practice.FieldLabel
import hu.repassylaszlo.tawa.practice.StepperButton
import hu.repassylaszlo.tawa.practice.fieldLabel
import hu.repassylaszlo.tawa.practice.rowTextStyle
import kotlinx.datetime.LocalDate

/**
 * Changes how many malas a day had in all: [initial], unless another is chosen. Shows the total this would make, and
 * [extra] while the day is [initial].
 */
@Composable
fun ChangeMalasDialog(
    mantra: MantraStats,
    onConfirm: (LocalDate, Int) -> Unit,
    onDismiss: () -> Unit,
    initial: LocalDate = mantra.lastDay,
    extra: @Composable () -> Unit = {},
) {
    // Stays the same day when midnight passes meanwhile.
    var date by rememberSaveable { mutableStateOf(initial) }
    // `null` until the number of the day is changed.
    var changed by rememberSaveable { mutableStateOf<Int?>(null) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    val malas = changed ?: mantra.malasOn(date)
    val save = { onConfirm(date, malas) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Str.mantras_change)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(Spacing.md)) {
                DayRow(date, isToday = date == mantra.lastDay, onClick = { choosing = true })
                val day = if (date == mantra.lastDay) Str.practice_facts_today else Str.mala_count_on_day
                MalaStepper(stringResource(day), malas, onChange = { changed = it }, onDone = save)
                val total = mantra.totalWith(date, malas)
                val text = pluralStringResource(Plural.mantras_malas, total, rememberNumberFormat().format(total))
                Text(stringResource(Str.mantras_new_total, text), style = rowTextStyle())
                if (date == initial) extra()
            }
        },
        confirmButton = { TextButton(onClick = save) { Text(stringResource(Str.mala_count_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Str.action_cancel)) } },
    )
    if (choosing) {
        DayPicker(
            initial = date,
            lastDay = mantra.lastDay,
            onPick = {
                date = it
                changed = null
                choosing = false
            },
            onDismiss = { choosing = false },
        )
    }
}

@Composable
private fun DayRow(date: LocalDate, isToday: Boolean, onClick: () -> Unit) {
    val dates = datePattern(stringResource(Str.date_pattern_long), appLocale())
    val day = if (isToday) stringResource(Str.mala_count_today) else dates.format(date)
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).heightIn(min = Dimens.SettingsRow),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(Str.mala_count_day, day), Modifier.weight(1f), style = rowTextStyle())
        Icon(TawaIcons.ChevronDown, contentDescription = null)
    }
}

/** The number can be typed too. Zero is an empty field, so that typing does not add digits to the zero. */
@Composable
private fun MalaStepper(label: String, malas: Int, onChange: (Int) -> Unit, onDone: () -> Unit) {
    Column {
        FieldLabel(label)
        Row(verticalAlignment = Alignment.CenterVertically) {
            StepperButton(
                text = stringResource(Str.practice_editor_decrement),
                enabled = malas > 0,
                onClick = { onChange(malas - 1) },
            )
            OutlinedTextField(
                value = if (malas == 0) "" else malas.toString(),
                onValueChange = { typed -> onChange(malaDigits(typed).toIntOrNull() ?: 0) },
                placeholder = { Text("0", Modifier.fillMaxWidth(), textAlign = TextAlign.Center) },
                textStyle = rowTextStyle().copy(textAlign = TextAlign.Center),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onDone() }),
                modifier = Modifier.weight(1f).padding(horizontal = Spacing.sm).fieldLabel(label),
            )
            StepperButton(
                text = stringResource(Str.practice_editor_increment),
                enabled = malas < MAX_MALAS_PER_ANSWER,
                onClick = { onChange(malas + 1) },
            )
        }
    }
}
