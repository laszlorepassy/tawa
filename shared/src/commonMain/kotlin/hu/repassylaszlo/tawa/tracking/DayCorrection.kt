package hu.repassylaszlo.tawa.tracking

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import hu.repassylaszlo.tawa.domain.model.PracticeType
import hu.repassylaszlo.tawa.practice.NumberStepper
import java.time.LocalDate

private const val MAX_TIMES = 99

/** What the pencil of a day can change, by the id of the practice. */
class DayCorrections(
    /** Those whose malas can be changed. */
    val mantras: Map<Long, MantraStats> = emptyMap(),
    /** The minutes by the slot ids of the sittings. */
    val onMinutes: (Long, LocalDate, Map<Long, Int>) -> Unit = { _, _, _ -> },
    val onMalas: (Long, LocalDate, Int) -> Unit = { _, _, _ -> },
    val onTimes: (Long, LocalDate, Int) -> Unit = { _, _, _ -> },
) {
    /** An archived mantra has no pencil. */
    fun canChange(practice: PracticeOfDay) = practice.type != PracticeType.COUNT || practice.practiceId in mantras
}

/** Asks for the minutes, the malas or the number of times of [practice] on [date]. */
@Composable
fun DayCorrectionDialog(
    practice: PracticeOfDay,
    date: LocalDate,
    corrections: DayCorrections,
    onDismiss: () -> Unit,
) {
    val id = practice.practiceId
    when (practice.type) {
        PracticeType.TIMED -> DayMinutesDialog(practice, onDismiss) {
            corrections.onMinutes(id, date, it)
            onDismiss()
        }

        PracticeType.COUNT -> corrections.mantras[id]?.let { mantra ->
            ChangeMalasDialog(mantra, initial = date, onDismiss = onDismiss, onConfirm = { day, malas ->
                corrections.onMalas(id, day, malas)
                onDismiss()
            })
        }

        PracticeType.UNTIMED -> DayTimesDialog(practice, onDismiss) {
            corrections.onTimes(id, date, it)
            onDismiss()
        }
    }
}

/** Asks how many times [practice] was done on a day. */
@Composable
private fun DayTimesDialog(practice: PracticeOfDay, onDismiss: () -> Unit, onSave: (Int) -> Unit) {
    var times by remember { mutableStateOf(practice.completed) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(practice.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                NumberStepper(
                    label = stringResource(Str.stats_times_done),
                    value = times,
                    onValueChange = { times = it },
                    range = 0..maxOf(MAX_TIMES, practice.completed),
                )
                if (times == 0 && practice.sittings.any { it.note != null }) Text(stringResource(Str.stats_note_lost))
            }
        },
        confirmButton = { TextButton(onClick = { onSave(times) }) { Text(stringResource(Str.mala_count_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Str.action_cancel)) } },
    )
}
