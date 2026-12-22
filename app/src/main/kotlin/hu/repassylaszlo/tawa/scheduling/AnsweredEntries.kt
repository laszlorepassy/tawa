package hu.repassylaszlo.tawa.scheduling

import hu.repassylaszlo.tawa.core.data.entity.EntryEntity

/**
 * `entries.slotId` of an answer that belongs to no reminder time. Room's ids start from 1, so it is never a real one.
 */
private const val ENTRY_SLOT_SENTINEL = 0L

/** The statuses that settle a reminder time. `MISSED` can still be corrected, so it is not one. */
private val ANSWERED_ENTRY_STATUSES = setOf("COMPLETED", "SKIPPED")

/** Whether one of these entries of a practice's day settles [slotId], under its own id or the [ENTRY_SLOT_SENTINEL]. */
internal fun List<EntryEntity>.answerSlot(slotId: Long): Boolean = any { it.answers(slotId) }

private fun EntryEntity.answers(slotId: Long): Boolean =
    status in ANSWERED_ENTRY_STATUSES && (this.slotId == slotId || this.slotId == ENTRY_SLOT_SENTINEL)
