package hu.repassylaszlo.tawa.tracking

import androidx.datastore.core.DataStore
import androidx.datastore.core.IOException
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import hu.repassylaszlo.tawa.core.data.AppDatabase
import hu.repassylaszlo.tawa.core.data.entity.EntryEntity
import hu.repassylaszlo.tawa.core.data.inTransaction
import hu.repassylaszlo.tawa.core.time.TimeProvider
import hu.repassylaszlo.tawa.domain.model.EntryStatus
import javax.inject.Inject
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

const val MALA_RECORDS_KEPT = 20

private val RECORDS = stringPreferencesKey("mala_log")
private val LOG_JSON = Json { ignoreUnknownKeys = true }

/**
 * [malas] recorded at one moment, or taken away if negative. [date] is the day they were recorded for, `null` if they
 * came from another device for more than one.
 */
@Serializable
data class MalaRecord(
    val practiceId: Long,
    val atEpochMs: Long,
    val date: String?,
    val malas: Int,
    val isFromSync: Boolean = false,
)

/**
 * When the last malas were recorded, so that one can see that nothing was counted twice. The malas themselves belong to
 * a day (see `malaTime`): this is of this device only, and is in no backup and not in the sync.
 */
class MalaLog @Inject constructor(
    private val database: AppDatabase,
    private val dataStore: DataStore<Preferences>,
    private val timeProvider: TimeProvider,
) {
    /** The oldest first. */
    val records: Flow<List<MalaRecord>> = dataStore.data.map { it.malaRecords() }.distinctUntilChanged()

    /** Runs [block] as one change, and notes what became of the malas of [date] by it. */
    suspend fun <T> noting(practiceId: Long, date: LocalDate, block: suspend () -> T): T {
        val entries = database.entryDao()
        var malas = 0
        val result = database.inTransaction {
            val before = entries.findByPracticeAndDate(practiceId, "$date").sumOf { it.malas }
            block().also {
                malas = entries.findByPracticeAndDate(practiceId, "$date").sumOf { it.malas } - before
            }
        }
        if (malas != 0) note(listOf(MalaRecord(practiceId, now(), "$date", malas)))
        return result
    }

    /** Notes what another device brought: one record for each practice, whose entries were [before] and are [after]. */
    suspend fun noteReceived(before: List<EntryEntity>, after: List<EntryEntity>) {
        val (old, new) = listOf(before, after).map { entries ->
            entries.groupBy { it.practiceId }.mapValues { (_, own) ->
                own.groupBy { it.date }.mapValues { (_, day) -> day.sumOf { it.malas } }
            }
        }
        val received = (old.keys + new.keys).mapNotNull { practiceId ->
            val (was, isNow) = old[practiceId].orEmpty() to new[practiceId].orEmpty()
            val changes = (was.keys + isNow.keys).associateWith { (isNow[it] ?: 0) - (was[it] ?: 0) }
                .filterValues { it != 0 }
            MalaRecord(practiceId, now(), changes.keys.singleOrNull(), changes.values.sum(), isFromSync = true)
                .takeIf { it.malas != 0 }
        }
        if (received.isNotEmpty()) note(received)
    }

    private fun now() = timeProvider.now().toEpochMilliseconds()

    /** The malas are safe by now, so neither a full disk nor a closing screen may make this look like a failure. */
    private suspend fun note(records: List<MalaRecord>) = withContext(NonCancellable) {
        val practices = database.practiceDao().findAllSnapshot().map { it.id }.toSet()
        try {
            dataStore.edit { stored ->
                val kept = (stored.malaRecords() + records)
                    // Deleted, or replaced by a backup.
                    .filter { it.practiceId in practices }
                    .groupBy { it.practiceId }
                    .flatMap { (_, own) -> own.takeLast(MALA_RECORDS_KEPT) }
                stored[RECORDS] = LOG_JSON.encodeToString(ListSerializer(MalaRecord.serializer()), kept)
            }
        } catch (_: IOException) {
            // Only the time of these is lost.
        }
    }
}

private val EntryEntity.malas: Int get() = value?.takeIf { status == EntryStatus.COMPLETED.name } ?: 0

private fun Preferences.malaRecords(): List<MalaRecord> = try {
    this[RECORDS]?.let { LOG_JSON.decodeFromString(ListSerializer(MalaRecord.serializer()), it) }.orEmpty()
} catch (_: SerializationException) {
    emptyList()
}
