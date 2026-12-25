package hu.repassylaszlo.tawa.tracking

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing

/** The longest sitting that can be entered: a whole day. */
internal const val MAX_SITTING_MINUTES = 1440

/** One sitting of a day; [name] tells which, and [minutes] are `null` while its length is not known. */
data class SittingLength(val slotId: Long, val name: String?, val minutes: Int?)

/**
 * The minutes typed for [sittings], those that changed by their slot ids; `null` while one of them cannot be saved. An
 * unknown length may stay unknown.
 */
internal fun changedMinutes(sittings: List<SittingLength>, typed: List<String>): Map<Long, Int>? {
    val changed = sittings.zip(typed).filter { (sitting, text) -> text != sitting.minutes?.toString().orEmpty() }
        .map { (sitting, text) -> sitting.slotId to text.toIntOrNull()?.takeIf { it in 1..MAX_SITTING_MINUTES } }
    return changed.mapNotNull { (slotId, minutes) -> minutes?.let { slotId to it } }.toMap()
        .takeIf { it.size == changed.size }
}

/** How long the sittings of one practice on one day were, to be entered or corrected afterwards; [extra] is below. */
@Composable
fun SittingMinutesDialog(
    practiceName: String,
    sittings: List<SittingLength>,
    onSave: (Map<Long, Int>) -> Unit,
    onDismiss: () -> Unit,
    extra: @Composable () -> Unit = {},
) {
    val typed = remember { sittings.map { it.minutes?.toString().orEmpty() }.toMutableStateList() }
    val changed = changedMinutes(sittings, typed)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(practiceName) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(Spacing.md)) {
                Text(stringResource(Str.stats_minutes_question))
                sittings.forEachIndexed { index, sitting ->
                    MinutesField(sitting.name, typed[index]) { typed[index] = it }
                }
                extra()
            }
        },
        confirmButton = {
            TextButton(onClick = { changed?.let(onSave) }, enabled = changed != null) {
                Text(stringResource(Str.mala_count_save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Str.action_cancel)) } },
    )
}

@Composable
private fun MinutesField(name: String?, text: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = text,
        onValueChange = { typed -> onChange(typed.filter(Char::isDigit).take(MAX_SITTING_MINUTES.toString().length)) },
        label = { Text(name ?: stringResource(Str.stats_minutes)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        modifier = Modifier.fillMaxWidth(),
    )
}
