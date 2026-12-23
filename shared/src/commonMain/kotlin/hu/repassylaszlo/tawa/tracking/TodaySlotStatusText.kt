package hu.repassylaszlo.tawa.tracking

import androidx.compose.runtime.Composable
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.domain.model.DayStatus
import hu.repassylaszlo.tawa.domain.model.EntryStatus

/** The words for an answer, read by TalkBack: on the screen there is a glyph. */

fun slotStatusLabel(status: EntryStatus) = when (status) {
    EntryStatus.COMPLETED -> Str.today_slot_completed
    EntryStatus.MISSED -> Str.today_slot_declined
    EntryStatus.SKIPPED -> Str.today_slot_skipped
    EntryStatus.UNKNOWN -> Str.today_slot_pending
}

fun dayStatusLabel(status: DayStatus) = when (status) {
    DayStatus.ALL_COMPLETED -> Str.today_status_all_completed
    DayStatus.PARTIAL -> Str.today_status_partial
    DayStatus.ALL_SKIPPED -> Str.today_status_all_skipped
    DayStatus.PENDING -> Str.today_status_pending
}

/** What a tap on an answered time does; [time] is given where the practice has several. */
@Composable
fun answeredRowDescription(practiceName: String, slot: TodaySlot, time: String?): String {
    val statusWord = stringResource(slotStatusLabel(slot.status))
    val spoken = if (time != null) "$time $statusWord" else statusWord
    return stringResource(Str.today_slot_change_a11y, practiceName, spoken)
}
