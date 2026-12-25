package hu.repassylaszlo.tawa.tracking

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import hu.repassylaszlo.tawa.core.ui.rememberTimeOfDayFormat
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing

/** The notes of the [sittings] of one practice on one day, as they are being typed. */
class DayNotes(val sittings: List<DoneSitting>) {
    val typed = sittings.map { it.note.orEmpty() }.toMutableStateList()

    /** The slot ids of the sittings to be deleted. */
    val removed = mutableStateListOf<Long>()

    /** Those that changed, by the slot ids of the sittings. */
    val changed: Map<Long, String>
        get() = sittings.zip(typed).filter { (sitting, _) -> sitting.slotId !in removed }
            .filter { (sitting, text) -> text.trim() != sitting.note.orEmpty().trim() }
            .associate { (sitting, text) -> sitting.slotId to text }
}

@Composable
fun rememberDayNotes(practice: PracticeOfDay): DayNotes = remember { DayNotes(practice.sittings) }

/** A field for each note; when there are more, the label tells whose it is. */
@Composable
fun DayNoteFields(notes: DayNotes) = Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
    val times = rememberTimeOfDayFormat()
    val note = stringResource(Str.practice_note_title)
    notes.sittings.forEachIndexed { index, sitting ->
        if (sitting.slotId in notes.removed) return@forEachIndexed
        val name = sittingName(sitting, times).takeIf { notes.sittings.size > 1 }
        OutlinedTextField(
            value = notes.typed[index],
            onValueChange = { notes.typed[index] = it },
            label = { Text(if (name == null) note else "$note ($name)") },
            minLines = NOTE_MIN_LINES,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
