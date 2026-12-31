package hu.repassylaszlo.tawa.sync

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import hu.repassylaszlo.tawa.core.time.TimeProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.datetime.TimeZone
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

private const val MAX_ENTRIES = 100
private const val MAX_DETAIL = 900
private const val MAX_CAUSES = 3
private const val MAX_FRAMES = 8

private val LOG = stringPreferencesKey("sync_log")
private val ENTRIES = ListSerializer(SyncLogEntry.serializer())

/** The path of a room, which tells the devices apart, stays out of the log, as it may be copied and sent to others. */
private val ROOM = Regex("/room/[0-9a-f/]+")

/** The address of the code, which makes each line of a stack trace long and says nothing. */
private val CODE_ADDRESS = Regex("""(https?|wasm|file)://[^\s)]*/""")

enum class SyncLogKind {
    SERVER_REACHED,
    NO_SERVER,
    LOST,
    PEER_HERE,
    PEER_GONE,
    IN_SYNC,
    UNREADABLE,
    OTHER_VERSION,
    NO_ANSWER,
    FAILED,
    STORED,
}

/** [count] times in a row, the last one at [time], in milliseconds since 1970. */
@Serializable
data class SyncLogEntry(val time: Long, val kind: SyncLogKind, val detail: String = "", val count: Int = 1)

/** What happened to the sync lately, so it can be seen why it does not work. It stays on this device. */
class SyncLog(private val dataStore: DataStore<Preferences>, private val timeProvider: TimeProvider) {
    /** The oldest first. */
    val entries: Flow<List<SyncLogEntry>> = dataStore.data.map(::entriesIn).distinctUntilChanged()

    /** Where the times of the [entries] are shown. */
    fun zone(): TimeZone = timeProvider.zone()

    suspend fun add(kind: SyncLogKind, detail: String = "") {
        val entry = SyncLogEntry(
            timeProvider.now().toEpochMilliseconds(), kind, detail.replace(ROOM, "/room/…").take(MAX_DETAIL),
        )
        dataStore.edit {
            val before = entriesIn(it)
            val last = before.lastOrNull()
            val after = if (last?.kind == entry.kind && last.detail == entry.detail) {
                before.dropLast(1) + entry.copy(count = last.count + 1)
            } else {
                before + entry
            }
            it[LOG] = Json.encodeToString(ENTRIES, after.takeLast(MAX_ENTRIES))
        }
    }

    internal suspend fun add(failure: RelayFailure) =
        add(if (failure.isAtOpening) SyncLogKind.NO_SERVER else SyncLogKind.LOST, failure.detail)

    suspend fun clear() {
        dataStore.edit { it -= LOG }
    }

    private fun entriesIn(stored: Preferences): List<SyncLogEntry> = try {
        stored[LOG]?.let { Json.decodeFromString(ENTRIES, it) }.orEmpty()
    } catch (_: SerializationException) {
        emptyList()
    }
}

/** A failure and what caused it, in the words of the system. */
internal fun describe(failure: Throwable): String = generateSequence(failure) { it.cause }
    .take(MAX_CAUSES)
    .joinToString(" ← ") { "${it::class.simpleName}: ${it.message.orEmpty()}" }

/** [describe] with where it was thrown: a failure that shows only on someone's device can be found no other way. */
internal fun describeWithPlace(failure: Throwable): String {
    val frames = generateSequence(failure) { it.cause }.take(MAX_CAUSES).last().stackTraceToString()
        .lineSequence().drop(1).map { it.trim().removePrefix("at ").replace(CODE_ADDRESS, "") }
        .filter { it.isNotEmpty() }.take(MAX_FRAMES)
    return (sequenceOf(describe(failure)) + frames).joinToString("\n")
}
