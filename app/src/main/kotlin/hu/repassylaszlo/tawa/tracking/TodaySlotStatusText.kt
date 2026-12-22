package hu.repassylaszlo.tawa.tracking

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.domain.model.DayStatus
import hu.repassylaszlo.tawa.domain.model.EntryStatus

/** The words for an answer, read by TalkBack: on the screen there is a glyph. */

internal fun slotStatusLabel(status: EntryStatus) = when (status) {
    EntryStatus.COMPLETED -> R.string.today_slot_completed
    EntryStatus.MISSED -> R.string.today_slot_declined
    EntryStatus.SKIPPED -> R.string.today_slot_skipped
    EntryStatus.UNKNOWN -> R.string.today_slot_pending
}

internal fun dayStatusLabel(status: DayStatus) = when (status) {
    DayStatus.ALL_COMPLETED -> R.string.today_status_all_completed
    DayStatus.PARTIAL -> R.string.today_status_partial
    DayStatus.ALL_SKIPPED -> R.string.today_status_all_skipped
    DayStatus.PENDING -> R.string.today_status_pending
}

/** What a tap on an answered time does; [time] is given where the practice has several. */
@Composable
internal fun answeredRowDescription(practiceName: String, slot: TodaySlot, time: String?): String {
    val statusWord = stringResource(slotStatusLabel(slot.status))
    val spoken = if (time != null) "$time $statusWord" else statusWord
    return stringResource(R.string.today_slot_change_a11y, practiceName, spoken)
}
