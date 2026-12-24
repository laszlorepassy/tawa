package hu.repassylaszlo.tawa.sync

import hu.repassylaszlo.tawa.core.data.AppDatabase
import hu.repassylaszlo.tawa.core.data.dao.EntryDao
import hu.repassylaszlo.tawa.core.data.dao.PracticeDao
import hu.repassylaszlo.tawa.core.data.dao.ReminderOccurrenceDao
import hu.repassylaszlo.tawa.core.data.dao.ReminderSlotDao
import hu.repassylaszlo.tawa.core.data.dao.SyncDao
import hu.repassylaszlo.tawa.core.data.entity.EntryEntity
import hu.repassylaszlo.tawa.core.data.entity.NO_SLOT
import hu.repassylaszlo.tawa.core.data.entity.OccurrenceState
import hu.repassylaszlo.tawa.core.data.entity.ReminderOccurrenceEntity
import hu.repassylaszlo.tawa.core.data.entity.SyncItemEntity
import hu.repassylaszlo.tawa.core.data.inTransaction
import hu.repassylaszlo.tawa.core.time.TimeProvider
import hu.repassylaszlo.tawa.practice.PresetNames
import hu.repassylaszlo.tawa.scheduling.OccurrencePlanner
import hu.repassylaszlo.tawa.scheduling.ReminderAlarms
import hu.repassylaszlo.tawa.scheduling.ReminderNotices
import hu.repassylaszlo.tawa.scheduling.answerSlot
import javax.inject.Inject

/** The DAOs [SyncTables] uses. */
data class SyncDaos @Inject constructor(
    val syncDao: SyncDao,
    val practiceDao: PracticeDao,
    val reminderSlotDao: ReminderSlotDao,
    val entryDao: EntryDao,
    val reminderOccurrenceDao: ReminderOccurrenceDao,
)

/** What makes the reminders follow the tables. */
data class SyncReminders @Inject constructor(
    val alarms: ReminderAlarms,
    val notices: ReminderNotices,
    val planner: OccurrencePlanner,
)

/** The tables of this device, as the state the others can be told, and the other way round. */
class SyncTables @Inject constructor(
    private val database: AppDatabase,
    private val daos: SyncDaos,
    private val reminders: SyncReminders,
    private val timeProvider: TimeProvider,
    presets: PresetNames,
) {
    private val merge = SyncMerge(presets)

    /** What this device knows now. */
    suspend fun read(device: String): SyncState = database.inTransaction { scan(device, readRows()).items }

    /** Takes over what [theirs] has and this device has not. Returns what all of them should know from now on. */
    suspend fun receive(theirs: SyncState, device: String): SyncState {
        var isChanged = false
        val closed = mutableListOf<Long>()
        val result = database.inTransaction {
            val rows = readRows()
            val journal = scan(device, rows)
            val merged = merge.merge(journal.items, theirs)
                .settleMalas(timeProvider.today())
            isChanged = merged != journal.items
            if (isChanged) {
                val occurrences = daos.syncDao.findOccurrences()
                save(journal, Journal(merged, TableWriter(daos, journal, merged, rows).write()))
                closed += closeOccurrences(occurrences, rows, readRows())
            }
            merged
        }
        closed.forEach {
            reminders.alarms.cancel(it)
            reminders.notices.cancel(it)
        }
        if (isChanged) reminders.planner.replanAll()
        return result
    }

    /** Whoever begins to sync has no past: it brings everything it has. */
    suspend fun forget() = daos.syncDao.deleteAllItems()

    private suspend fun readRows() =
        TableRows(daos.practiceDao.findAllSnapshot(), daos.syncDao.findSlots(), daos.syncDao.findEntries())

    private suspend fun scan(device: String, rows: TableRows): Journal {
        val stored = daos.syncDao.findItems()
        val items = stored.map { it.toItem() }.associateBy { it.key }
        val localIds = stored.mapNotNull { row -> row.localId?.let { row.toKey() to it } }.toMap()
        val before = Journal(items, localIds)
        return before.scan(rows, device, timeProvider.now()).also { save(before, it) }
    }

    private suspend fun save(before: Journal, after: Journal) {
        val (old, new) = listOf(before, after).map { journal ->
            journal.items.mapValues { (key, item) -> item.toEntity(journal.localIds[key]) }
        }
        daos.syncDao.deleteItems(old.filterKeys { it !in new }.values.toList())
        daos.syncDao.saveItems(new.filter { (key, row) -> old[key] != row }.values.toList())
    }

    /**
     * A reminder answered on another device is closed here too, and one whose answer was taken back there is open
     * again. Returns the ids whose alarm and notification have to go.
     */
    private suspend fun closeOccurrences(
        occurrences: List<ReminderOccurrenceEntity>,
        before: TableRows,
        after: TableRows,
    ): List<Long> {
        val practices = after.practices.map { it.id }.toSet()
        val slots = after.slots.map { it.id to it.practiceId }.toSet()
        val (answeredBefore, answeredAfter) = listOf(before, after).map { rows ->
            rows.entries.groupBy { it.practiceId to it.date }
        }
        return occurrences.filter { occurrence ->
            val isGone = occurrence.practiceId !in practices ||
                (occurrence.slotId != NO_SLOT && occurrence.slotId to occurrence.practiceId !in slots)
            val isAnswered = answeredAfter.answers(occurrence)
            when {
                isGone -> daos.reminderOccurrenceDao.deleteById(occurrence.id)
                isAnswered && occurrence.state in OccurrenceState.OPEN ->
                    daos.reminderOccurrenceDao.upsert(occurrence.copy(state = OccurrenceState.RESOLVED))
                !isAnswered && occurrence.state == OccurrenceState.RESOLVED && answeredBefore.answers(occurrence) ->
                    daos.reminderOccurrenceDao.upsert(occurrence.copy(state = OccurrenceState.FIRED))
            }
            isGone || (isAnswered && occurrence.state in OccurrenceState.OPEN)
        }.map { it.id }
    }
}

private fun Map<Pair<Long, String>, List<EntryEntity>>.answers(occurrence: ReminderOccurrenceEntity): Boolean {
    val entries = this[occurrence.practiceId to occurrence.scheduledDate].orEmpty()
    return entries.any { it.slotId == occurrence.slotId } || entries.answerSlot(occurrence.slotId)
}

private fun SyncItemEntity.toKey() = SyncKey(SyncKind.valueOf(kind), practice, uid)

private fun SyncItemEntity.toItem() = SyncItem(
    key = toKey(),
    at = atEpochMs,
    content = content?.let { SYNC_JSON.decodeFromString(SyncContent.serializer(), it) },
    aliasOf = aliasOf,
)

private fun SyncItem.toEntity(localId: Long?) = SyncItemEntity(
    kind = key.kind.name,
    practice = key.practice,
    uid = key.uid,
    atEpochMs = at,
    content = content?.let { SYNC_JSON.encodeToString(SyncContent.serializer(), it) },
    aliasOf = aliasOf,
    localId = localId,
)
