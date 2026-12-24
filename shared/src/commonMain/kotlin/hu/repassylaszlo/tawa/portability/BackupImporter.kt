package hu.repassylaszlo.tawa.portability

import hu.repassylaszlo.tawa.core.data.AppDatabase
import hu.repassylaszlo.tawa.core.data.Daos
import hu.repassylaszlo.tawa.core.data.entity.NO_SLOT
import hu.repassylaszlo.tawa.core.data.inTransaction
import hu.repassylaszlo.tawa.domain.model.EntryStatus
import hu.repassylaszlo.tawa.scheduling.OccurrencePlanner
import hu.repassylaszlo.tawa.scheduling.ReminderAlarms
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeParseException
import javax.inject.Inject
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

private val IMPORT_JSON = Json { ignoreUnknownKeys = true }

/** Why an import was refused; [importFailureMessage] says it in words. */
sealed interface ImportFailure {
    /** The file could not be read at all. */
    data object UnreadableFile : ImportFailure

    /** Unparseable JSON, or JSON that is not a Tawa backup at all. */
    data object MalformedFile : ImportFailure

    data class UnsupportedVersion(val fileVersion: Int) : ImportFailure
}

/** Thrown by [BackupImporter.parseAndValidate], so before anything is written. */
class MalformedBackupException(val failure: ImportFailure, cause: Throwable? = null) :
    Exception("Backup rejected: $failure", cause)

/** A newer [BackupFile.formatVersion] refuses the whole import instead of importing partially. */
class UnsupportedBackupVersionException(val fileVersion: Int) :
    Exception("Backup rejected: unsupported format version $fileVersion") {
    val failure: ImportFailure.UnsupportedVersion = ImportFailure.UnsupportedVersion(fileVersion)
}

class BackupImporter @Inject constructor(
    private val daos: Daos,
    private val database: AppDatabase,
    private val alarms: ReminderAlarms,
    private val occurrencePlanner: OccurrencePlanner,
) {
    /** Throws [MalformedBackupException] or [UnsupportedBackupVersionException]; never writes. */
    fun parseAndValidate(json: String): BackupFile {
        val backup = decode(json)
        if (backup.formatVersion > CURRENT_BACKUP_FORMAT_VERSION) {
            throw UnsupportedBackupVersionException(backup.formatVersion)
        }
        if (backup.format != BACKUP_FORMAT_NAME || !backup.practices.all(BackupPractice::isValid)) {
            throw MalformedBackupException(ImportFailure.MalformedFile)
        }
        return backup
    }

    private fun decode(json: String): BackupFile = try {
        IMPORT_JSON.decodeFromString(BackupFile.serializer(), json)
    } catch (e: SerializationException) {
        throw MalformedBackupException(ImportFailure.MalformedFile, e)
    } catch (e: IllegalArgumentException) {
        throw MalformedBackupException(ImportFailure.MalformedFile, e)
    }

    /**
     * Replaces everything with [backup], which has to come from [parseAndValidate]. All of it is written or
     * none of it.
     */
    suspend fun replaceAll(backup: BackupFile) {
        val armedOccurrenceIds = daos.practiceDao.findAllSnapshot()
            .flatMap { daos.reminderOccurrenceDao.findByPracticeId(it.id) }
            .map { it.id }

        database.inTransaction {
            daos.practiceDao.deleteAll()
            backup.practices.forEach { insertPractice(it) }
        }

        armedOccurrenceIds.forEach { alarms.cancel(it) }
        occurrencePlanner.replanAll()
    }

    private suspend fun insertPractice(practice: BackupPractice) {
        val newPracticeId = daos.practiceDao.insert(practice.toEntity())
        val slotIdMap: Map<Long, Long> = practice.slots.associate { slot ->
            slot.id to daos.reminderSlotDao.insert(slot.toEntity(newPracticeId))
        }
        practice.entryEntities(newPracticeId, slotIdMap).forEach { daos.entryDao.insert(it) }
    }
}

private const val MINUTES_PER_DAY = 24 * 60
internal val ENTRY_STATUSES = setOf(EntryStatus.COMPLETED, EntryStatus.MISSED, EntryStatus.SKIPPED).map { it.name }

/** Whether the app can work with every value: one bad date in the database would stop it at each start. */
private fun BackupPractice.isValid(): Boolean =
    isInstant(createdAt) && archivedAt.let { it == null || isDate(it) } &&
        slots.all { it.id > 0 && isTime(it.minuteOfDay) } &&
        slots.distinctBy { it.id }.size == slots.size &&
        slots.distinctBy { it.minuteOfDay }.size == slots.size &&
        entries.all(BackupEntry::isValid) &&
        entries.distinctBy { it.date to (it.slotId ?: NO_SLOT) }.size == entries.size

private fun BackupEntry.isValid(): Boolean =
    isDate(date) && isInstant(answeredAt) && status in ENTRY_STATUSES &&
        (value ?: 0) >= 0 && (minutes ?: 0) >= 0 && isTime(minuteOfDay ?: 0)

internal fun isTime(minuteOfDay: Int): Boolean = minuteOfDay in 0 until MINUTES_PER_DAY

internal fun isDate(text: String): Boolean = parses { LocalDate.parse(text) }

internal fun isInstant(text: String): Boolean = parses { Instant.parse(text) }

private fun parses(parse: () -> Unit): Boolean = try {
    parse()
    true
} catch (_: DateTimeParseException) {
    false
}
