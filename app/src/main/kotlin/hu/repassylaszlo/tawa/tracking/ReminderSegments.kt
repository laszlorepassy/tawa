package hu.repassylaszlo.tawa.tracking

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import hu.repassylaszlo.tawa.core.ui.theme.Dimens
import hu.repassylaszlo.tawa.domain.model.EntryStatus

private val SEGMENT_GAP = 3.dp

/** One segment per reminder of the day, lit once it is done. */
@Composable
internal fun ReminderSegments(slots: List<TodaySlot>) {
    Row(horizontalArrangement = Arrangement.spacedBy(SEGMENT_GAP)) {
        slots.forEach { slot ->
            val used = slot.status == EntryStatus.COMPLETED
            val colors = MaterialTheme.colorScheme
            Spacer(
                Modifier
                    .weight(1f, fill = false)
                    .size(Dimens.ReminderSegmentWidth, Dimens.ReminderSegmentHeight)
                    .background(
                        if (used) colors.primary else colors.surfaceContainerHighest,
                        RoundedCornerShape(Dimens.ReminderSegmentHeight / 2),
                    ),
            )
        }
    }
}
