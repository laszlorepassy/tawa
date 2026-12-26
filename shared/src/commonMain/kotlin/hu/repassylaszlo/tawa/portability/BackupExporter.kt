package hu.repassylaszlo.tawa.portability

import hu.repassylaszlo.tawa.core.data.Daos
import hu.repassylaszlo.tawa.core.time.TimeProvider
import hu.repassylaszlo.tawa.domain.at
import javax.inject.Inject
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.format
import kotlinx.datetime.format.char
import kotlinx.serialization.json.Json

private val EXPORT_JSON = Json { prettyPrint = true }

/** `20261223-184500` */
private val FILENAME_TIMESTAMP = LocalDateTime.Format {
    year()
    monthNumber()
    day()
    char('-')
    hour()
    minute()
    second()
}
private const val FILENAME_START = "tawa-backup-"
private const val FILENAME_END = ".json"

/** When the file was made that [BackupExporter.fileName] named so; `null` for any other name. */
internal fun backupTime(fileName: String): LocalDateTime? = try {
    LocalDateTime.parse(fileName.removeSurrounding(FILENAME_START, FILENAME_END), FILENAME_TIMESTAMP)
} catch (_: IllegalArgumentException) {
    null
}

class BackupExporter @Inject constructor(
    private val daos: Daos,
    private val timeProvider: TimeProvider,
    private val settings: SettingsBackup,
) {
    suspend fun buildBackup(): BackupFile {
        val practices = daos.practiceDao.findAllSnapshot().map { practice ->
            val slots = daos.reminderSlotDao.findByPracticeId(practice.id)
            val entries = daos.entryDao.findByPracticeId(practice.id)
            practice.toBackup(
                slots = slots.map { it.toBackup() },
                entries = entries.map { it.toBackup() },
            )
        }
        return BackupFile(
            format = BACKUP_FORMAT_NAME,
            formatVersion = formatVersionOf(practices),
            exportedAt = timeProvider.now().toString(),
            exportedAtZone = timeProvider.zone().id,
            practices = practices,
            settings = settings.read(),
        )
    }

    fun serialize(backup: BackupFile): String = EXPORT_JSON.encodeToString(BackupFile.serializer(), backup)

    /** The file name offered in the system's picker, where it can still be changed. */
    fun fileName(): String {
        val at = timeProvider.now().at(timeProvider.zone())
        return FILENAME_START + at.format(FILENAME_TIMESTAMP) + FILENAME_END
    }
}
