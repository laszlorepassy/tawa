package hu.repassylaszlo.tawa.tracking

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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import hu.repassylaszlo.tawa.R

private const val MAX_MALAS_PER_ANSWER = 9999
private const val MAX_DIGITS = 4

/** The number of malas typed so far, or `null` while it is not a number that can be saved. */
internal fun parseMalaCount(text: String): Int? = text.trim().toIntOrNull()?.takeIf { it in 1..MAX_MALAS_PER_ANSWER }

/**
 * The one question a mantra practice asks: how many malas. Shown by the Today screen and by
 * [hu.repassylaszlo.tawa.reminding.MalaCountActivity] for a reminder's "Yes".
 */
@Composable
internal fun MalaCountDialog(practiceName: String, initial: Int?, onConfirm: (Int) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf(initial?.toString().orEmpty()) }
    val malas = parseMalaCount(text)
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(practiceName) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { typed -> text = typed.filter(Char::isDigit).take(MAX_DIGITS) },
                label = { Text(stringResource(R.string.mala_count_label)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { malas?.let(onConfirm) }),
                modifier = Modifier.focusRequester(focus),
            )
        },
        confirmButton = {
            TextButton(onClick = { malas?.let(onConfirm) }, enabled = malas != null) {
                Text(stringResource(R.string.mala_count_save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
