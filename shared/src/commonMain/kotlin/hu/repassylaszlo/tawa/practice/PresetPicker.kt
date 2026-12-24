package hu.repassylaszlo.tawa.practice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import hu.repassylaszlo.tawa.core.ui.component.PrimaryPillButton
import hu.repassylaszlo.tawa.core.ui.rememberTimeOfDayFormat
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Dimens
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import hu.repassylaszlo.tawa.domain.model.PracticeType

/**
 * One tick per [PracticePreset]; any number can be ticked together. A preset in
 * [present] is already in the app: it shows as ticked and cannot be added again.
 */
@Composable
fun PresetPicker(
    selected: Set<PracticePreset>,
    onToggle: (PracticePreset) -> Unit,
    modifier: Modifier = Modifier,
    present: Set<PracticePreset> = emptySet(),
) {
    Column(modifier) {
        PracticePreset.entries.forEach { preset ->
            PresetRow(preset, checked = preset in selected, added = preset in present, onToggle = { onToggle(preset) })
        }
    }
}

/** [PresetPicker] with its own ticks and the button that confirms them. */
@Composable
fun PresetForm(
    present: Set<PracticePreset>,
    onAdd: (Set<PracticePreset>) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selected by rememberSaveable { mutableStateOf(emptySet<PracticePreset>()) }
    val missing = selected - present
    Column(modifier) {
        PresetPicker(selected = selected, onToggle = { selected = selected.toggled(it) }, present = present)
        PrimaryPillButton(
            text = stringResource(Str.presets_add),
            onClick = { onAdd(missing) },
            enabled = missing.isNotEmpty(),
            modifier = Modifier.padding(top = Spacing.lg),
        )
    }
}

fun Set<PracticePreset>.toggled(preset: PracticePreset): Set<PracticePreset> =
    if (preset in this) this - preset else this + preset

/** The whole row is one [Role.Checkbox] node, like `SettingsSwitchRow`. */
@Composable
private fun PresetRow(preset: PracticePreset, checked: Boolean, added: Boolean, onToggle: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Dimens.SettingsRow)
            .toggleable(
                value = checked || added,
                enabled = !added,
                role = Role.Checkbox,
                onValueChange = { onToggle() },
            )
            .padding(vertical = Spacing.md),
    ) {
        Checkbox(
            checked = checked || added,
            onCheckedChange = null,
            enabled = !added,
            modifier = Modifier.padding(end = Spacing.md),
        )
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(
                stringResource(preset.titleRes),
                style = MaterialTheme.typography.bodyLarge,
                color = if (added) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            )
            Text(
                if (added) stringResource(Str.presets_added) else presetDetail(preset),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** What will be created, read from the same data that creates it. */
@Composable
private fun presetDetail(preset: PracticePreset): String {
    val timeFormat = rememberTimeOfDayFormat()
    val practice = preset.practices.first()
    return when {
        preset.practices.size > 1 -> stringResource(
            Str.presets_detail_group,
            preset.practices.map { stringResource(it.nameRes) }.joinToString(),
        )
        practice.type == PracticeType.TIMED && practice.reminders.size == 2 -> stringResource(
            Str.presets_detail_timed_twice,
            practice.timerMinutes,
            timeFormat.format(practice.reminders.first()),
            timeFormat.format(practice.reminders.last()),
        )
        practice.type == PracticeType.TIMED -> stringResource(
            Str.presets_detail_timed,
            practice.reminders.map { practice.lengths[it] ?: practice.timerMinutes }.toSet().sorted().joinToString("–"),
            practice.reminders.size,
            timeFormat.format(practice.reminders.first()),
            timeFormat.format(practice.reminders.last()),
        )
        practice.type == PracticeType.UNTIMED -> stringResource(Str.presets_detail_untimed)
        else -> stringResource(Str.presets_detail_count, timeFormat.format(practice.reminders.first()))
    }
}
