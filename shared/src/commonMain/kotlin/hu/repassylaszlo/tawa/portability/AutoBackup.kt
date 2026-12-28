package hu.repassylaszlo.tawa.portability

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.sqlite.SQLiteException
import hu.repassylaszlo.tawa.core.ioDispatcher
import hu.repassylaszlo.tawa.core.time.TimeProvider
import hu.repassylaszlo.tawa.domain.at
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate

private const val DAYS_BETWEEN_BACKUPS = 7L
private val BETWEEN_BACKUPS: Duration = DAYS_BETWEEN_BACKUPS.days

/** After one that failed. */
private val BETWEEN_TRIES: Duration = 1.hours
internal const val KEPT_BACKUPS = 5

/** The weekly backup: the folder it goes into, `null` when it is off, and how the last one went. */
data class AutoBackupState(
    val folderName: String? = null,
    val savedOn: LocalDate? = null,
    val failed: Boolean = false,
)

/**
 * Saves everything once a week: into the standard folder of the device, or one the user chose, unless it is turned off.
 * The setting belongs to this device.
 */
class AutoBackup(
    private val dataStore: DataStore<Preferences>,
    private val places: BackupPlaces,
    private val exporter: BackupExporter,
    private val timeProvider: TimeProvider,
) {
    private val mutex = Mutex()

    val state: Flow<AutoBackupState> = dataStore.data.map { stored ->
        AutoBackupState(
            folderName = folderOf(stored)?.let { stored[FOLDER_NAME_KEY] ?: places.nameOf(it) },
            savedOn = stored[LAST_KEY]?.let { Instant.fromEpochMilliseconds(it).at(timeProvider.zone()).date },
            failed = stored[FAILED_KEY] ?: false,
        )
    }

    private fun folderOf(stored: Preferences): String? =
        stored[FOLDER_KEY] ?: places.standard.takeUnless { stored[OFF_KEY] == true }

    /** Saves there at once, so it turns out right away whether it can. */
    suspend fun choose(address: String) = mutex.withLock {
        val former = dataStore.data.first()[FOLDER_KEY]
        if (address != former) {
            forget(former)
            val name = onDisk {
                places.keep(address)
                places.nameOf(address)
            }
            dataStore.edit {
                it[FOLDER_KEY] = address
                it[FOLDER_NAME_KEY] = name
            }
        }
        dataStore.edit { it.remove(OFF_KEY) }
        save(address)
    }

    /** The backups already made stay where they are. */
    suspend fun turnOff() = mutex.withLock {
        forget(dataStore.data.first()[FOLDER_KEY])
        dataStore.edit { it[OFF_KEY] = true }
    }

    /** Also what was saved into the standard folder, for which [address] is `null`: another folder starts afresh. */
    private suspend fun forget(address: String?) {
        dataStore.edit { stored ->
            val all = listOf(FOLDER_KEY, FOLDER_NAME_KEY, FILES_KEY, LAST_KEY, LAST_TRY_KEY, FAILED_KEY)
            all.forEach { key -> stored.remove(key) }
        }
        if (address != null) onDisk { places.forget(address) }
    }

    /** May be called at any time. */
    suspend fun saveIfDue() = mutex.withLock {
        val stored = dataStore.data.first()
        val address = folderOf(stored)
        val isDue = isOver(stored[LAST_KEY], BETWEEN_BACKUPS) && isOver(stored[LAST_TRY_KEY], BETWEEN_TRIES)
        if (address != null && isDue) save(address)
    }

    /** Also when [since] is still to come: the clock was wrong then. */
    private fun isOver(since: Long?, wait: Duration): Boolean {
        val now = timeProvider.now().toEpochMilliseconds()
        return since == null || now < since || now >= since + wait.inWholeMilliseconds
    }

    private suspend fun save(address: String) {
        val now = timeProvider.now().toEpochMilliseconds()
        val backup = try {
            exporter.buildBackup()
        } catch (_: SQLiteException) {
            null
        }
        // An app that was just installed must not push out the backups of the one before.
        if (backup?.practices?.isEmpty() == true) {
            dataStore.edit { it[LAST_TRY_KEY] = now }
            return
        }
        val folder = places.open(address)
        val written = backup?.let { onDisk { folder.write(exporter.fileName(), exporter.serialize(it)) } }
        var tooOld = emptyList<String>()
        dataStore.edit {
            it[LAST_TRY_KEY] = now
            it[FAILED_KEY] = written == null
            if (written != null) {
                val files = it[FILES_KEY].orEmpty().lines().filter(String::isNotEmpty) - written + written
                tooOld = files.dropLast(KEPT_BACKUPS)
                it[FILES_KEY] = files.takeLast(KEPT_BACKUPS).joinToString("\n")
                it[LAST_KEY] = now
            }
        }
        onDisk { tooOld.forEach { folder.delete(it) } }
    }

    @Suppress("InjectDispatcher") // A folder in the cloud may be slow.
    private suspend fun <T> onDisk(work: suspend () -> T): T = withContext(ioDispatcher) { work() }

    private companion object {
        val FOLDER_KEY = stringPreferencesKey("auto_backup_folder")
        val OFF_KEY = booleanPreferencesKey("auto_backup_off")
        val FOLDER_NAME_KEY = stringPreferencesKey("auto_backup_folder_name")

        /** Only these are ever deleted: the folder may have other files in it. One in each line. */
        val FILES_KEY = stringPreferencesKey("auto_backup_files")
        val LAST_KEY = longPreferencesKey("auto_backup_last")
        val LAST_TRY_KEY = longPreferencesKey("auto_backup_last_try")
        val FAILED_KEY = booleanPreferencesKey("auto_backup_failed")
    }
}
