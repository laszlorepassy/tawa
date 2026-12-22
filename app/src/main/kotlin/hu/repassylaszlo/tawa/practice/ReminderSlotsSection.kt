package hu.repassylaszlo.tawa.practice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import hu.repassylaszlo.tawa.domain.model.ReminderSlot

/**
 * The practice's daily reminder times: any number of them, or none at all, in which case the practice is still
 * on Today but nothing rings.
 */
@Composable
fun ReminderSlotsSection(slots: List<ReminderSlot>, onSlotAction: (SlotAction) -> Unit) {
    Column(modifier = Modifier.padding(top = Spacing.xl)) {
        FieldLabel(stringResource(R.string.practice_editor_slots_label))
        slots.forEachIndexed { index, slot ->
            ReminderSlotRow(index = index, slot = slot, onSlotAction = onSlotAction)
        }
        if (slots.isEmpty()) {
            Text(
                stringResource(R.string.practice_editor_reminder_time_none),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (hasRepeatedTime(slots)) {
            Text(
                stringResource(R.string.practice_editor_slot_repeated),
                modifier = Modifier.padding(top = Spacing.xs),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
        TextButton(onClick = { onSlotAction(SlotAction.Add) }, modifier = Modifier.padding(top = Spacing.xs)) {
            Text(stringResource(R.string.practice_editor_slot_add))
        }
    }
}

/**
 * The time has a line of its own: beside the checkbox and the button there is no room for it on a narrow phone
 * or with large text.
 */
@Composable
private fun ReminderSlotRow(index: Int, slot: ReminderSlot, onSlotAction: (SlotAction) -> Unit) {
    ReminderTimeField(
        minuteOfDay = slot.minuteOfDay,
        onMinuteOfDayChange = { onSlotAction(SlotAction.SetTime(index, it)) },
    )
    // With large text the button moves below the checkbox instead of squeezing its label.
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = slot.enabled,
                onCheckedChange = { onSlotAction(SlotAction.SetEnabled(index, it)) },
            )
            Text(
                stringResource(R.string.practice_editor_slot_enabled_label),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TextButton(onClick = { onSlotAction(SlotAction.Remove(index)) }) {
            Text(stringResource(R.string.practice_editor_slot_remove))
        }
    }
    RowDivider()
}
