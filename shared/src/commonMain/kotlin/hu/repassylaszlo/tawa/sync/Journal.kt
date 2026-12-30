package hu.repassylaszlo.tawa.sync

import hu.repassylaszlo.tawa.core.data.entity.EntryEntity
import hu.repassylaszlo.tawa.core.data.entity.NO_SLOT
import hu.repassylaszlo.tawa.core.data.entity.PracticeEntity
import hu.repassylaszlo.tawa.core.data.entity.ReminderSlotEntity
import hu.repassylaszlo.tawa.reminding.Prayers
import kotlin.uuid.Uuid
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/** What `sync_items` holds: the [items], and which row of this device each belongs to. */
data class Journal(val items: SyncState = emptyMap(), val localIds: Map<SyncKey, Long> = emptyMap())

/** The tables that are synced, as they are now. */
data class TableRows(
    val practices: List<PracticeEntity>,
    val slots: List<ReminderSlotEntity>,
    val entries: List<EntryEntity>,
    val prayers: Prayers = Prayers(),
)

/**
 * Finds out what changed in the tables since the last look. This way nothing that writes them has to know of the sync.
 */
fun Journal.scan(rows: TableRows, device: String, now: Instant): Journal =
    Scan(this, device, now.toEpochMilliseconds()).apply { read(rows) }.result()

/** A [Journal] while it is written. */
internal class JournalDraft(before: Journal, private val now: Long) {
    val items = before.items.toMutableMap()
    val localIds = mutableMapOf<SyncKey, Long>()

    fun record(key: SyncKey, content: SyncContent?, firstAt: Long, changedAt: Long = now) {
        val known = items[key]
        if (known == null) {
            items[key] = SyncItem(key, firstAt, content)
        } else if (known.content != content) {
            items[key] = known.changed(content, changedAt)
        }
    }

    /** Only this device writes [key], so its changes are numbered; when they were made is nobody's business. */
    fun count(key: SyncKey, amount: Int) = record(key, AmountContent(amount), firstAt = 0, changedAt = 0)

    /**
     * Malas have no time, see `malaTime`, so changes of theirs are numbered too. They begin at the end of their day:
     * then what was done wins over a "No" given to the same reminder on another device.
     */
    fun recordEntry(key: SyncKey, row: EntryEntity) {
        val answeredAt = Instant.parse(row.answeredAt)
        if (row.value == null) {
            record(key, row.toContent(), firstAt = answeredAt.toEpochMilliseconds())
        } else {
            val endOfDay = answeredAt.plus(1.days).toEpochMilliseconds()
            record(key, row.toContent(), firstAt = endOfDay, changedAt = endOfDay)
        }
    }

    fun recordGone(item: SyncItem) = record(
        item.key, null, firstAt = now, changedAt = if (item.entry?.value == null) now else 0,
    )
}

private class Scan(private val before: Journal, private val device: String, private val now: Long) {
    private val draft = JournalDraft(before, now)
    private val items = draft.items
    private val localIds = draft.localIds
    private val answers = mutableSetOf<SyncKey>()
    private val prayers = mutableSetOf<SyncKey>()

    fun read(rows: TableRows) {
        val practices = readPractices(rows.practices)
        val slots = readSlots(rows.slots, practices)
        readEntries(rows.entries, practices, slots)
        readPrayers(rows, practices)
        removeVanished()
    }

    fun result(): Journal {
        // Nothing has to be remembered of what a deleted practice had.
        items.keys.removeAll {
            it.kind != SyncKind.PRACTICE && it.practice.isNotEmpty() && !items.isLive(practiceKey(it.practice))
        }
        return Journal(items, localIds)
    }

    /** The names of the practices by row id. */
    private fun readPractices(rows: List<PracticeEntity>): Map<Long, String> {
        val known = knownRows(SyncKind.PRACTICE)
        return rows.sortedBy { it.id }.associate { row ->
            val key = known[row.id] ?: practiceKey(Uuid.random().toString())
            val isNew = key !in items
            draft.record(key, row.toContent(), firstAt = Instant.parse(row.createdAt).toEpochMilliseconds())
            localIds[key] = row.id
            val offset = row.malaOffset + items.missingMalas(key.practice)
            if (items[offsetKey(key.practice)].amount != offset) {
                draft.record(offsetKey(key.practice), AmountContent(offset), firstAt = if (isNew) 0 else now)
            }
            if (isNew) originKey(key.practice, device).let { items[it] = SyncItem(it, at = 0) }
            row.id to key.practice
        }
    }

    private fun readSlots(rows: List<ReminderSlotEntity>, practices: Map<Long, String>): Map<Long, SyncKey> {
        val known = knownRows(SyncKind.SLOT)
        return rows.filter { it.practiceId in practices }.sortedBy { it.id }.associate { row ->
            val practice = practices.getValue(row.practiceId)
            val ofMinute = SyncKey(SyncKind.SLOT, practice, row.minuteOfDay.toString())
            val key = known[row.id]
                ?: if (ofMinute in items) ofMinute.copy(uid = Uuid.random().toString()) else ofMinute
            val isPracticeNew = practiceKey(practice) !in before.items
            val content = SlotContent(row.minuteOfDay, row.enabled, row.timerMinutes)
            draft.record(key, content, firstAt = if (isPracticeNew) items[practiceKey(practice)]?.at ?: now else now)
            localIds[key] = row.id
            row.id to key
        }
    }

    private fun readEntries(rows: List<EntryEntity>, practices: Map<Long, String>, slots: Map<Long, SyncKey>) {
        val extras = ExtraScan(draft, before, device)
        rows.filter { it.practiceId in practices }.forEach { row ->
            val practice = practices.getValue(row.practiceId)
            val slot = if (row.slotId == NO_SLOT) NO_SLOT_UID else slots[row.slotId]?.uid
            if (slot == null) {
                extras.read(practice, row)
            } else {
                val key = answerKey(practice, row.date, slot)
                answers += key
                draft.recordEntry(key, row)
            }
        }
        extras.finish(answers, slots.values.toSet())
    }

    private fun readPrayers(rows: TableRows, practices: Map<Long, String>) {
        rows.prayers.toContents(rows.practices, practices).forEach { (key, content) ->
            prayers += key
            // Whoever joins does not know when this was chosen, and does not write over what was chosen since.
            draft.record(key, content, firstAt = 0)
        }
    }

    private fun removeVanished() {
        items.values.filter { it.content != null }.forEach { item ->
            val isHere = when (item.key.kind) {
                SyncKind.OFFSET, SyncKind.ORIGIN, SyncKind.DAY -> true
                SyncKind.ANSWER -> item.key in answers
                SyncKind.PRAYER -> item.key in prayers
                // The malas of a deleted reminder time are part of their day.
                SyncKind.EXTRA -> item.key in localIds || item.entry?.value != null
                else -> item.key in localIds
            }
            if (!isHere) draft.recordGone(item)
        }
    }

    private fun knownRows(kind: SyncKind): Map<Long, SyncKey> =
        before.localIds.entries.filter { (key, _) -> key.kind == kind && items.isLive(key) }
            .associate { (key, id) -> id to key }
}
