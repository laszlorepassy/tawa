package hu.repassylaszlo.tawa.tracking

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import hu.repassylaszlo.tawa.core.ui.appLocale
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import java.text.NumberFormat

private const val MAX_TOTAL_DIGITS = 6

/** Asks where a mantra practice stands, malas from before the app included. Zero is a valid answer. */
@Composable
fun MalaTotalDialog(practiceName: String, current: Int, onConfirm: (Int) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf(current.toString()) }
    val total = text.toIntOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(practiceName) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { typed -> text = typed.filter(Char::isDigit).take(MAX_TOTAL_DIGITS) },
                label = { Text(stringResource(Str.mantras_total_label)) },
                supportingText = {
                    val mantras = (total ?: 0).toLong() * MANTRAS_PER_MALA
                    val number = NumberFormat.getIntegerInstance(appLocale()).format(mantras)
                    Text(stringResource(Str.mantras_total_supporting, number))
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            )
        },
        confirmButton = {
            TextButton(onClick = { total?.let(onConfirm) }, enabled = total != null) {
                Text(stringResource(Str.mala_count_save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Str.action_cancel)) } },
    )
}
