package hu.repassylaszlo.tawa.tracking

import hu.repassylaszlo.tawa.domain.model.EntryStatus
import hu.repassylaszlo.tawa.domain.model.PracticeType

/** The countdown a pending time of a timed practice can start, or `null` where there is none to start. */
internal fun SlotActions.startSitting(row: TodayPracticeRow, slot: TodaySlot): (() -> Unit)? = onStartSitting
    ?.takeIf { slot.status == EntryStatus.UNKNOWN && row.goal.type == PracticeType.TIMED }
    ?.let { start -> { start(row, slot) } }
