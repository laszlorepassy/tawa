@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package hu.repassylaszlo.tawa.practice

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.TimePickerDialogDefaults
import androidx.compose.material3.TimePickerDisplayMode
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import hu.repassylaszlo.tawa.core.ui.TimeOfDayFormat
import hu.repassylaszlo.tawa.core.ui.rememberTimeOfDayFormat
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Dimens

private const val MINUTES_PER_HOUR = 60

/** Test tag of the button that switches between clock dial and keyboard; its label is Material's own text. */
const val REMINDER_TIME_MODE_TOGGLE_TEST_TAG = "reminder_time_mode_toggle"

/** One reminder time of the editor. */
@Composable
fun ReminderTimeField(
    minuteOfDay: Int,
    onMinuteOfDayChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showPicker by rememberSaveable { mutableStateOf(false) }
    // One [TimeOfDayFormat] for the row and its picker, so the two agree.
    val timeFormat = rememberTimeOfDayFormat()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = Dimens.SettingsRow)
            .clickable(role = Role.Button, onClick = { showPicker = true }),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val time = timeFormat.format(minuteOfDay)
        val rowText = MaterialTheme.typography.bodyLarge
        Text(
            time,
            style = rowText.copy(fontFeatureSettings = TABULAR_FIGURES),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
    if (showPicker) {
        ReminderTimePickerDialog(
            initialMinuteOfDay = minuteOfDay,
            timeFormat = timeFormat,
            onConfirm = {
                showPicker = false
                onMinuteOfDayChange(it)
            },
            onDismiss = { showPicker = false },
        )
    }
}

private const val TABULAR_FIGURES = "tnum"

/** Material's clock dial, with keyboard entry one tap away. */
@Composable
private fun ReminderTimePickerDialog(
    initialMinuteOfDay: Int,
    timeFormat: TimeOfDayFormat,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val state = rememberTimePickerState(
        initialHour = initialMinuteOfDay / MINUTES_PER_HOUR,
        initialMinute = initialMinuteOfDay % MINUTES_PER_HOUR,
        is24Hour = timeFormat.is24Hour,
    )
    var dialRequested by rememberSaveable { mutableStateOf(true) }
    val windowHeight = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }
    val dialFits = windowHeight >= TimePickerDialogDefaults.MinHeightForTimePicker
    val showDial = dialRequested && dialFits
    val displayMode = if (showDial) TimePickerDisplayMode.Picker else TimePickerDisplayMode.Input
    TimePickerDialog(
        onDismissRequest = onDismiss,
        title = { TimePickerDialogDefaults.Title(displayMode = displayMode) },
        modeToggleButton = if (dialFits) {
            {
                TimePickerDialogDefaults.DisplayModeToggle(
                    onDisplayModeChange = { dialRequested = !dialRequested },
                    displayMode = displayMode,
                    modifier = Modifier.testTag(REMINDER_TIME_MODE_TOGGLE_TEST_TAG),
                )
            }
        } else {
            null
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(state.hour * MINUTES_PER_HOUR + state.minute) }) {
                Text(stringResource(Str.action_ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Str.action_cancel)) }
        },
    ) {
        if (showDial) TimePicker(state) else TimeInput(state)
    }
}
