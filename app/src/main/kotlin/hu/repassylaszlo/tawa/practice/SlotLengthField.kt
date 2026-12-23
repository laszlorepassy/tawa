package hu.repassylaszlo.tawa.practice

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.ui.rememberTimeOfDayFormat
import hu.repassylaszlo.tawa.domain.model.ReminderSlot

/** The length of the sitting at one reminder time, in colour where it is not the practice's. */
@Composable
internal fun SlotLengthField(slot: ReminderSlot, practiceMinutes: Int, onMinutesChange: (Int?) -> Unit) {
    var showDialog by rememberSaveable { mutableStateOf(false) }
    val title = stringResource(
        R.string.practice_editor_slot_length_title,
        rememberTimeOfDayFormat().format(slot.minuteOfDay),
    )
    val minutes = slot.timerMinutes ?: practiceMinutes
    val value = stringResource(R.string.minutes_value, minutes)
    TextButton(
        onClick = { showDialog = true },
        modifier = Modifier.semantics { contentDescription = "$title, $value" },
    ) {
        val colors = MaterialTheme.colorScheme
        Text(value, color = if (slot.timerMinutes == null) colors.onSurfaceVariant else colors.primary)
    }
    if (showDialog) {
        SlotLengthDialog(
            title = title,
            initialMinutes = minutes,
            practiceMinutes = practiceMinutes,
            onConfirm = {
                showDialog = false
                onMinutesChange(it)
            },
            onDismiss = { showDialog = false },
        )
    }
}

@Composable
private fun SlotLengthDialog(
    title: String,
    initialMinutes: Int,
    practiceMinutes: Int,
    onConfirm: (Int?) -> Unit,
    onDismiss: () -> Unit,
) {
    var minutes by rememberSaveable { mutableIntStateOf(initialMinutes) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                TimerLengthField(minutes = minutes, onMinutesChange = { minutes = it })
                TextButton(onClick = { onConfirm(null) }) {
                    val length = stringResource(R.string.minutes_value, practiceMinutes)
                    Text(stringResource(R.string.practice_editor_slot_length_default, length))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(minutes) }) { Text(stringResource(R.string.action_ok)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}
