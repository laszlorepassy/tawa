@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package hu.repassylaszlo.tawa.core.ui.component

import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Asks for a day, [lastDay] being the last that can be chosen. */
@Composable
fun DayPicker(initial: LocalDate, lastDay: LocalDate, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = !dayOf(utcTimeMillis).isAfter(lastDay)
            override fun isSelectableYear(year: Int) = year <= lastDay.year
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { state.selectedDateMillis?.let { onPick(dayOf(it)) } }) {
                Text(stringResource(Str.action_ok))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Str.action_cancel)) } },
    ) {
        DatePicker(state)
    }
}

/** The picker counts its days in UTC, whatever the phone's zone is. */
private fun dayOf(utcTimeMillis: Long): LocalDate =
    Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate()
