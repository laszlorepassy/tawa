package hu.repassylaszlo.tawa.reminding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.text.style.TextOverflow
import hu.repassylaszlo.tawa.core.ui.component.HintedIconButton
import hu.repassylaszlo.tawa.core.ui.component.SingleChoiceDialog
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing

private const val MAX_NAME_LENGTH = 40

/** The saved sets, the [used] one, and what is done with them. */
data class SavedSets(
    val sets: List<SittingSet> = emptyList(),
    val used: String? = null,
    val onUse: (SittingSet) -> Unit = {},
    val onSave: (String) -> Unit = {},
    val onDelete: (String) -> Unit = {},
)

/** The one place of the [saved] sets: a tap on a name sets the timer to it, and the icons save and delete. */
@Composable
internal fun SittingSetStrip(choice: TimerChoice, saved: SavedSets) {
    var isSaving by rememberSaveable { mutableStateOf(false) }
    var isDeleting by rememberSaveable { mutableStateOf(false) }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm, Alignment.CenterHorizontally),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        saved.sets.forEach { set ->
            FilterChip(
                selected = set.name == saved.used,
                onClick = { saved.onUse(set) },
                label = { Text(set.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            )
        }
        Row {
            HintedIconButton(TawaIcons.Save, stringResource(Str.sitting_set_save)) { isSaving = true }
            if (saved.sets.isNotEmpty()) {
                HintedIconButton(TawaIcons.Bin, stringResource(Str.sitting_set_delete)) { isDeleting = true }
            }
        }
    }
    if (isSaving) {
        val practice = choice.practices.find { it.id == choice.practiceId }?.name
        val length = stringResource(Str.minutes_value, choice.minutes)
        SaveSetDialog(saved, listOfNotNull(practice, length).joinToString(", "), onClose = { isSaving = false })
    }
    if (isDeleting) DeleteSetDialog(saved, onClose = { isDeleting = false })
}

/** Asks for the name of a new set, offering [suggested]. */
@Composable
internal fun SaveSetDialog(saved: SavedSets, suggested: String, onClose: () -> Unit) {
    var typed by rememberSaveable { mutableStateOf(suggested.take(MAX_NAME_LENGTH)) }
    val name = typed.trim()
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(Str.sitting_set_save)) },
        text = {
            OutlinedTextField(
                value = typed,
                onValueChange = { typed = it.take(MAX_NAME_LENGTH) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(Str.sitting_set_name)) },
                supportingText = {
                    val isTaken = saved.sets.any { it.name == name }
                    Text(stringResource(if (isTaken) Str.sitting_set_replaces else Str.sitting_set_supporting))
                },
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    saved.onSave(name)
                    onClose()
                },
                enabled = name.isNotEmpty(),
            ) { Text(stringResource(Str.mala_count_save)) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(Str.action_cancel)) } },
    )
}

/** Asks whether to delete the set in use; with none in use, first which one. */
@Composable
internal fun DeleteSetDialog(saved: SavedSets, onClose: () -> Unit) {
    var chosen by rememberSaveable { mutableStateOf(saved.used) }
    val name = chosen
    if (name == null) {
        SingleChoiceDialog(
            title = stringResource(Str.sitting_set_delete),
            options = saved.sets.map { it.name to it.name },
            selected = null,
            onSelect = { chosen = it },
            onDismiss = onClose,
        )
        return
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(Str.practice_delete_dialog_title, name)) },
        confirmButton = {
            TextButton(
                onClick = {
                    saved.onDelete(name)
                    onClose()
                },
            ) { Text(stringResource(Str.practice_list_delete)) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(Str.action_cancel)) } },
    )
}
