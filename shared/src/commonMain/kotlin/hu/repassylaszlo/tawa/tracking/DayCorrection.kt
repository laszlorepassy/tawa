package hu.repassylaszlo.tawa.tracking

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import hu.repassylaszlo.tawa.domain.model.Practice
import hu.repassylaszlo.tawa.domain.model.PracticeType
import hu.repassylaszlo.tawa.practice.NumberStepper
import kotlinx.datetime.LocalDate

internal const val MAX_TIMES = 99

/** What the pencil of a day can change, by the id of the practice. */
@Suppress("LongParameterList")
class DayCorrections(
    /** Those whose malas can be changed. */
    val mantras: Map<Long, MantraStats> = emptyMap(),
    /** The minutes by the slot ids of the sittings. */
    val onMinutes: (Long, LocalDate, Map<Long, Int>) -> Unit = { _, _, _ -> },
    val onMalas: (Long, LocalDate, Int) -> Unit = { _, _, _ -> },
    val onTimes: (Long, LocalDate, Int) -> Unit = { _, _, _ -> },
    /** The changed notes by the slot ids of the sittings, and what to do when they are written. */
    val onNotes: (Long, LocalDate, Map<Long, String>, () -> Unit) -> Unit = { _, _, _, next -> next() },
    /** Deletes sittings by their slot ids. */
    val onDelete: (Long, LocalDate, List<Long>) -> Unit = { _, _, _ -> },
    /** Adds the minutes, malas or times of a practice to a day, with a note. `null` where nothing can be added. */
    val onAdd: ((Practice, LocalDate, Int, String) -> Unit)? = null,
) {
    /** An archived mantra has no pencil. */
    fun canChange(practice: PracticeOfDay) = practice.type != PracticeType.COUNT || practice.practiceId in mantras
}

/** Asks for the minutes, the malas or the number of times of [practice] on [date], and for its notes. */
@Composable
fun DayCorrectionDialog(
    practice: PracticeOfDay,
    date: LocalDate,
    corrections: DayCorrections,
    onDismiss: () -> Unit,
) {
    val id = practice.practiceId
    val notes = rememberDayNotes(practice)
    // The notes first: what changes the day may move them to another sitting.
    val save = { change: () -> Unit ->
        corrections.onNotes(id, date, notes.changed, change)
        onDismiss()
    }
    when (practice.type) {
        PracticeType.TIMED -> DayMinutesDialog(practice, notes, onDismiss) { minutes ->
            save {
                corrections.onMinutes(id, date, minutes)
                if (notes.removed.isNotEmpty()) corrections.onDelete(id, date, notes.removed.toList())
            }
        }

        PracticeType.COUNT -> corrections.mantras[id]?.let { mantra ->
            ChangeMalasDialog(
                mantra,
                onConfirm = { day, malas -> save { corrections.onMalas(id, day, malas) } },
                onDismiss = onDismiss,
                initial = date,
                extra = { DayNoteFields(notes) },
            )
        }

        PracticeType.UNTIMED -> DayTimesDialog(practice, notes, onDismiss) { times ->
            save { corrections.onTimes(id, date, times) }
        }
    }
}

/** Asks how many times [practice] was done on a day. */
@Composable
private fun DayTimesDialog(
    practice: PracticeOfDay,
    notes: DayNotes,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit,
) {
    var times by remember { mutableStateOf(practice.completed) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(practice.name) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(Spacing.md)) {
                NumberStepper(
                    label = stringResource(Str.stats_times_done),
                    value = times,
                    onValueChange = { times = it },
                    range = 0..maxOf(MAX_TIMES, practice.completed),
                )
                if (times == 0 && practice.sittings.any { it.note != null }) Text(stringResource(Str.stats_note_lost))
                DayNoteFields(notes)
            }
        },
        confirmButton = { TextButton(onClick = { onSave(times) }) { Text(stringResource(Str.mala_count_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Str.action_cancel)) } },
    )
}
