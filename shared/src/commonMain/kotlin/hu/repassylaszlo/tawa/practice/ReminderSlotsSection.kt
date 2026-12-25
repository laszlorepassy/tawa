package hu.repassylaszlo.tawa.practice

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.rememberTimeOfDayFormat
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import hu.repassylaszlo.tawa.domain.model.ReminderSlot

private val CHIP_HEIGHT = 40.dp
private val REMOVE_ICON_SIZE = 18.dp

/** In the place of an index: the time that is asked is of a new reminder. */
private const val NEW_SLOT = -1

/**
 * The practice's daily reminder times: any number of them, or none at all, in which case the practice is still
 * among the practices but nothing rings. One that an earlier version switched off is not shown. With [addsAtOnce] the
 * time of a new one is asked right away, once.
 */
@Composable
fun ReminderSlotsSection(slots: List<ReminderSlot>, onSlotAction: (SlotAction) -> Unit, addsAtOnce: Boolean = false) {
    var asked by rememberSaveable { mutableStateOf<Int?>(null) }
    val place = remember { BringIntoViewRequester() }
    var hasAsked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(addsAtOnce) {
        if (addsAtOnce && !hasAsked) {
            // The section has no place on the screen before the first frame.
            withFrameNanos {}
            place.bringIntoView()
            hasAsked = true
            asked = NEW_SLOT
        }
    }
    Column(modifier = Modifier.padding(top = Spacing.xl).bringIntoViewRequester(place)) {
        FieldLabel(stringResource(Str.practice_editor_slots_label))
        if (slots.none { it.enabled }) {
            Text(
                stringResource(Str.practice_editor_reminder_time_none),
                modifier = Modifier.padding(bottom = Spacing.sm),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        SlotChips(slots, onChange = { asked = it }, onRemove = { onSlotAction(SlotAction.Remove(it)) })
        if (hasRepeatedTime(slots)) {
            Text(
                stringResource(Str.practice_editor_slot_repeated),
                modifier = Modifier.padding(top = Spacing.xs),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
    asked?.let { index ->
        ReminderTimePickerDialog(
            initialMinuteOfDay = slots.getOrNull(index)?.minuteOfDay ?: firstFreeTime(slots.enabledTimes()),
            timeFormat = rememberTimeOfDayFormat(),
            onConfirm = {
                asked = null
                onSlotAction(if (index == NEW_SLOT) SlotAction.Add(it) else SlotAction.SetTime(index, it))
            },
            onDismiss = { asked = null },
        )
    }
}

/** The times next to each other in their order, then the way to a new one. The callbacks get the index in [slots]. */
@Composable
private fun SlotChips(slots: List<ReminderSlot>, onChange: (Int) -> Unit, onRemove: (Int) -> Unit) = FlowRow(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    verticalArrangement = Arrangement.spacedBy(Spacing.sm),
) {
    val timeFormat = rememberTimeOfDayFormat()
    slots.withIndex().filter { it.value.enabled }.sortedBy { it.value.minuteOfDay }.forEach { (index, slot) ->
        val time = timeFormat.format(slot.minuteOfDay)
        SlotChip(time, onClick = { onChange(index) }) {
            Box(
                Modifier.size(CHIP_HEIGHT).clickable(role = Role.Button) { onRemove(index) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    TawaIcons.Close,
                    contentDescription = "${stringResource(Str.practice_editor_slot_remove)}, $time",
                    modifier = Modifier.size(REMOVE_ICON_SIZE),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    SlotChip(stringResource(Str.practice_editor_slot_add), onClick = { onChange(NEW_SLOT) }, isAction = true)
}

/** [end] is a part of the chip with a tap of its own. */
@Composable
private fun SlotChip(
    text: String,
    onClick: () -> Unit,
    isAction: Boolean = false,
    end: @Composable (() -> Unit)? = null,
) = Surface(
    shape = MaterialTheme.shapes.small,
    color = if (isAction) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceContainerHigh,
    border = if (isAction) BorderStroke(1.dp, MaterialTheme.colorScheme.outline) else null,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .heightIn(min = CHIP_HEIGHT)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(start = Spacing.md, end = if (end == null) Spacing.md else Spacing.xs),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text,
                style = MaterialTheme.typography.bodyLarge,
                color = if (isAction) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
        }
        end?.invoke()
    }
}
