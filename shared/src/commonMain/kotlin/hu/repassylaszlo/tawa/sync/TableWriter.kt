package hu.repassylaszlo.tawa.sync

import hu.repassylaszlo.tawa.core.data.Daos
import hu.repassylaszlo.tawa.core.data.dao.isMalaDay
import hu.repassylaszlo.tawa.core.data.dao.malaTime
import hu.repassylaszlo.tawa.core.data.entity.EntryEntity
import hu.repassylaszlo.tawa.core.data.entity.NO_SLOT
import hu.repassylaszlo.tawa.tracking.MANTRAS_PER_MALA
import kotlinx.datetime.LocalDate

/** Makes the tables of this device say what [after] says. Has to run in a transaction. */
internal class TableWriter(
    private val daos: Daos,
    private val before: Journal,
    private val after: SyncState,
    private val rows: TableRows,
) {
    /** Returns the row of each thing, for the journal. */
    suspend fun write(): Map<SyncKey, Long> {
        val practices = writePractices()
        val slots = writeSlots(practices)
        val extras = writeEntries(practices, slots)
        // What is not live has no row, and the row of a day belongs to all that count in it.
        return (practices + slots + extras).filterKeys(after::isLive)
    }

    /**
     * The rows that can be kept. One of a thing that became part of another goes on as that, unless it has a row of
     * its own.
     */
    private fun keptRows(kind: SyncKind): Map<SyncKey, Long> =
        before.localIds.entries.filter { it.key.kind == kind }
            .sortedBy { after.isLive(it.key) }
            .associate { (key, id) -> after.current(key) to id }
            .filterKeys(after::isLive)

    private suspend fun writePractices(): Map<SyncKey, Long> {
        val kept = keptRows(SyncKind.PRACTICE)
        val stored = rows.practices.associateBy { it.id }
        (stored.keys - kept.values.toSet()).forEach { daos.practiceDao.deleteById(it) }
        val loose = looseMantras()
        return after.ofKind(SyncKind.PRACTICE).filter { it.practice != null }.associate { item ->
            val mantras = loose[item.key] ?: 0
            // A mala that fills up here is new to the others: the next scan finds it in the starting total.
            val offset = after.shownOffset(item.key.practice) + mantras / MANTRAS_PER_MALA
            val row = item.practice?.toEntity(kept[item.key] ?: 0, offset, mantras % MANTRAS_PER_MALA)
            item.key to when {
                row == null -> 0L
                row.id == 0L -> daos.practiceDao.insert(row)
                else -> row.id.also { if (stored[it] != row) daos.practiceDao.update(row) }
            }
        }
    }

    /** The single mantras of this device. Practices that became one bring theirs together. */
    private fun looseMantras(): Map<SyncKey, Int> {
        val stored = rows.practices.associate { it.id to it.looseMantras }
        return before.localIds.entries.filter { it.key.kind == SyncKind.PRACTICE }
            .groupBy({ after.current(it.key) }, { stored[it.value] ?: 0 })
            .mapValues { (_, mantras) -> mantras.sum() }
    }

    private suspend fun writeSlots(practices: Map<SyncKey, Long>): Map<SyncKey, Long> {
        val stored = rows.slots.associateBy { it.id }
        val kept = keptRows(SyncKind.SLOT)
            .filter { (key, id) -> stored[id]?.practiceId == practices[practiceKey(key.practice)] }
        (stored.keys - kept.values.toSet()).forEach { daos.reminderSlotDao.deleteById(it) }
        val wanted = after.ofKind(SyncKind.SLOT).mapNotNull { item ->
            val practiceId = practices[practiceKey(item.key.practice)] ?: return@mapNotNull null
            item.slot?.let { item.key to it.toEntity(kept[item.key] ?: 0, practiceId) }
        }
        // Two reminders may trade times, and no two rows may have the same one even for a moment.
        wanted.mapNotNull { (_, row) -> stored[row.id]?.takeIf { it.minuteOfDay != row.minuteOfDay } }
            .forEach { daos.reminderSlotDao.update(it.copy(minuteOfDay = -it.id.toInt())) }
        return wanted.associate { (key, row) ->
            key to when {
                row.id == 0L -> daos.reminderSlotDao.insert(row)
                else -> row.id.also { if (stored[it] != row) daos.reminderSlotDao.update(row) }
            }
        }
    }

    /** Returns the slot ids of the extras. */
    private suspend fun writeEntries(practices: Map<SyncKey, Long>, slots: Map<SyncKey, Long>): Map<SyncKey, Long> {
        val stored = rows.entries.associateBy { it.place }
        val lowest = rows.entries.groupBy { it.practiceId to it.date }
            .mapValues { (_, entries) -> minOf(entries.minOf { it.slotId }, NO_SLOT) }.toMutableMap()
        val nextSlotId = { practiceId: Long, date: String ->
            ((lowest[practiceId to date] ?: NO_SLOT) - 1).also { lowest[practiceId to date] = it }
        }
        val extras = extraSlotIds(practices, nextSlotId)
        val others = after.values.mapNotNull { item ->
            val practiceId = practices[practiceKey(item.key.practice)] ?: return@mapNotNull null
            val slotId = when {
                item.entry == null || item.isOfMalaDay -> null
                item.key.kind != SyncKind.ANSWER -> extras[item.key]
                item.key.answeredSlot == NO_SLOT_UID -> NO_SLOT
                else -> slots[SyncKey(SyncKind.SLOT, item.key.practice, item.key.answeredSlot)]
            }
            slotId?.let { item.entry?.toEntity(practiceId, it) }
        }
        val wanted = (malaRows(practices, nextSlotId) + others).associateBy { it.place }
        (stored - wanted.keys).values.forEach {
            daos.entryDao.deleteByPracticeDateSlot(it.practiceId, it.date, it.slotId)
        }
        wanted.forEach { (place, row) ->
            if (stored[place]?.copy(id = 0) != row) daos.entryDao.upsert(row)
        }
        return extras
    }

    /** An extra keeps its slot id; a new one gets the next free one of its day, as in `EntryDao.nextExtraSlotId`. */
    private fun extraSlotIds(practices: Map<SyncKey, Long>, next: (Long, String) -> Long): Map<SyncKey, Long> {
        val kept = before.localIds.filterKeys { key ->
            key.kind == SyncKind.EXTRA && after.isLive(key) &&
                before.localIds[practiceKey(key.practice)] == practices[practiceKey(key.practice)]
        }
        return kept + after.values
            .filter { it.key.kind == SyncKind.EXTRA && it.content != null && !it.isOfMalaDay && it.key !in kept }
            .sortedBy { it.entry?.answeredAt }
            .associate { item ->
                val practiceId = practices[practiceKey(item.key.practice)] ?: 0L
                item.key to next(practiceId, item.entry?.date.orEmpty())
            }
    }

    /** One row for the malas of each day, as in `addMalas`. */
    private fun malaRows(practices: Map<SyncKey, Long>, next: (Long, String) -> Long): List<EntryEntity> {
        val kept = rows.entries.filter { it.isMalaDay }.associate { (it.practiceId to it.date) to it.slotId }
        return after.malaDays().filterValues { it > 0 }.mapNotNull { (day, malas) ->
            val practiceId = practices[practiceKey(day.practice)] ?: return@mapNotNull null
            val time = malaTime(LocalDate.parse(day.date))
            EntryContent(day.date, COMPLETED, value = malas, answeredAt = time, source = SOURCE_IN_APP)
                .toEntity(practiceId, kept[practiceId to day.date] ?: next(practiceId, day.date))
        }
    }
}

/** It has no row of its own, see [malaDays]. */
private val SyncItem.isOfMalaDay: Boolean
    get() = key.kind == SyncKind.EXTRA && entry?.value != null

private val EntryEntity.place get() = Triple(practiceId, date, slotId)
