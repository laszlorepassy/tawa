package hu.repassylaszlo.tawa.sync

import hu.repassylaszlo.tawa.core.data.AppDatabase
import hu.repassylaszlo.tawa.core.data.Daos
import hu.repassylaszlo.tawa.core.data.entity.EntryEntity
import hu.repassylaszlo.tawa.core.data.entity.NO_SLOT
import hu.repassylaszlo.tawa.core.data.entity.OccurrenceState
import hu.repassylaszlo.tawa.core.data.entity.PracticeEntity
import hu.repassylaszlo.tawa.core.data.entity.ReminderOccurrenceEntity
import hu.repassylaszlo.tawa.core.data.entity.SyncItemEntity
import hu.repassylaszlo.tawa.core.data.inTransaction
import hu.repassylaszlo.tawa.core.time.TimeProvider
import hu.repassylaszlo.tawa.practice.PresetNames
import hu.repassylaszlo.tawa.reminding.SittingSettingsStore
import hu.repassylaszlo.tawa.scheduling.OccurrencePlanner
import hu.repassylaszlo.tawa.scheduling.ReminderAlarms
import hu.repassylaszlo.tawa.scheduling.answerSlot
import hu.repassylaszlo.tawa.tracking.MalaLog
import kotlin.time.Instant
import kotlinx.coroutines.flow.first

/** What makes the reminders follow the tables. */
data class SyncReminders(
    val alarms: ReminderAlarms,
    val planner: OccurrencePlanner,
)

/** The tables of this device, as the state the others can be told, and the other way round. */
@Suppress("LongParameterList") // What the synced things are stored in, and what follows from them.
class SyncTables(
    private val database: AppDatabase,
    private val daos: Daos,
    private val reminders: SyncReminders,
    private val timeProvider: TimeProvider,
    presets: PresetNames,
    private val malaLog: MalaLog,
    private val sittings: SittingSettingsStore,
) {
    private val syncDao = database.syncDao()
    private val merge = SyncMerge(presets)

    /** What is synced apart from the tables. */
    val prayers get() = sittings.prayers

    /** What this device knows now. */
    suspend fun read(device: String): SyncState = database.inTransaction { scan(device, readRows()).items }

    /** Takes over what [theirs] has and this device has not. Returns what all of them should know from now on. */
    suspend fun receive(theirs: SyncState, device: String): SyncState {
        var isChanged = false
        val closed = mutableListOf<Long>()
        var entries = emptyList<EntryEntity>() to emptyList<EntryEntity>()
        val result = database.inTransaction {
            val rows = stage("read rows") { readRows() }
            val journal = stage("scan") { scan(device, rows) }
            val merged = stage("merge") { merge.merge(journal.items, theirs).settleMalas() }
            isChanged = merged != journal.items
            if (isChanged) {
                val occurrences = stage("occurrences") { syncDao.findOccurrences() }
                stage("write") { save(journal, Journal(merged, TableWriter(daos, journal, merged, rows).write())) }
                stage("prayers") { sittings.follow(journal, merged, rows.practices) }
                val written = stage("read rows") { readRows() }
                closed += stage("occurrences") { closeOccurrences(occurrences, rows, written) }
                entries = rows.entries to written.entries
            }
            merged
        }
        closed.forEach { reminders.alarms.cancel(it) }
        stage("mala log") { malaLog.noteReceived(entries.first, entries.second) }
        if (isChanged) stage("replan") { reminders.planner.replanAll() }
        return result
    }

    /** Whoever begins to sync has no past: it brings everything it has. */
    suspend fun forget() = database.inTransaction { syncDao.forgetItems() }

    private suspend fun readRows() =
        TableRows(
            daos.practiceDao.findAllSnapshot(), syncDao.findSlots(), syncDao.findEntries(), sittings.prayers.first(),
        )

    private suspend fun scan(device: String, rows: TableRows): Journal {
        val stored = storedItems()
        val items = stored.map { it.toItem() }.associateBy { it.key }
        val localIds = stored.mapNotNull { row -> row.localId?.let { row.toKey() to it } }.toMap()
        val before = Journal(items, localIds)
        return before.scan(rows, device, timeProvider.now()).also { save(before, it) }
    }

    private suspend fun storedItems(): List<SyncItemEntity> {
        val stored = syncDao.findItems()
        val current = stored.withoutSharedMantras()
        if (current != stored) {
            syncDao.deleteItems(stored - current.toSet())
            syncDao.saveItems(current - stored.toSet())
        }
        return current
    }

    private suspend fun save(before: Journal, after: Journal) {
        val (old, new) = listOf(before, after).map { journal ->
            journal.items.mapValues { (key, item) -> item.toEntity(journal.localIds[key]) }
        }
        syncDao.deleteItems(old.filterKeys { it !in new }.values.toList())
        syncDao.saveItems(new.filter { (key, row) -> old[key] != row }.values.toList())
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

internal fun SyncItemEntity.toItem() = SyncItem(
    key = toKey(),
    at = atEpochMs,
    content = content?.let { SYNC_JSON.decodeFromString(SyncContent.serializer(), it) },
    aliasOf = aliasOf,
)

internal fun SyncItem.toEntity(localId: Long?) = SyncItemEntity(
    kind = key.kind.name,
    practice = key.practice,
    uid = key.uid,
    atEpochMs = at,
    content = content?.let { SYNC_JSON.encodeToString(SyncContent.serializer(), it) },
    aliasOf = aliasOf,
    localId = localId,
)

/**
 * What is kept by a practice's creation goes with it when that changes, as when two devices find that two practices
 * are one; then the prayers are made what [merged] says.
 */
private suspend fun SittingSettingsStore.follow(before: Journal, merged: SyncState, rows: List<PracticeEntity>) {
    val created = rows.associate { it.id to it.createdAt }
    before.localIds.forEach { (key, id) ->
        if (key.kind != SyncKind.PRACTICE) return@forEach
        val old = created[id] ?: return@forEach
        val new = merged[merged.current(key)]?.practice?.createdAt ?: return@forEach
        if (old != new) move(Instant.parse(old).toString(), Instant.parse(new).toString())
    }
    setPrayers(merged.toPrayers())
}
