package hu.repassylaszlo.tawa.scheduling

import hu.repassylaszlo.tawa.core.data.entity.EntryEntity
import hu.repassylaszlo.tawa.core.data.entity.NO_SLOT

/** The statuses that settle a reminder time. `MISSED` can still be corrected, so it is not one. */
private val ANSWERED_ENTRY_STATUSES = setOf("COMPLETED", "SKIPPED")

/** Whether one of these entries of a practice's day settles [slotId], under its own id or the [NO_SLOT]. */
fun List<EntryEntity>.answerSlot(slotId: Long): Boolean = any { it.answers(slotId) }

private fun EntryEntity.answers(slotId: Long): Boolean =
    status in ANSWERED_ENTRY_STATUSES && (this.slotId == slotId || this.slotId == NO_SLOT)
