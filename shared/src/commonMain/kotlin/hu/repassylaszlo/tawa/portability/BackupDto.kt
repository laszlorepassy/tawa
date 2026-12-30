package hu.repassylaszlo.tawa.portability

import hu.repassylaszlo.tawa.domain.model.PracticeType
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/** Raised when an app from before the change could no longer read the file. */
const val CURRENT_BACKUP_FORMAT_VERSION = 2

/** All that a backup without an untimed practice needs, so that the apps from before those can still read it. */
private const val FORMAT_VERSION_BEFORE_UNTIMED = 1

/** The version of a file with these [practices]. An older app would take an untimed practice for a timed one. */
internal fun formatVersionOf(practices: List<BackupPractice>): Int =
    if (practices.any { it.practiceType == PracticeType.UNTIMED.name }) {
        CURRENT_BACKUP_FORMAT_VERSION
    } else {
        FORMAT_VERSION_BEFORE_UNTIMED
    }

const val BACKUP_FORMAT_NAME = "tawa.backup"

/** The backup file. Keys a file has beyond these are ignored. */
@Serializable
data class BackupFile(
    val format: String,
    val formatVersion: Int,
    val exportedAt: String,
    val exportedAtZone: String,
    val practices: List<BackupPractice>,
    /** See [SettingsBackup]. Files of earlier versions do not have them. */
    val settings: Map<String, JsonElement>? = null,
)

@Serializable
data class BackupPractice(
    val id: Long,
    val name: String,
    val colorArgb: Int,
    val notes: String?,
    val archived: Boolean,
    val archivedAt: String?,
    val createdAt: String,
    val slots: List<BackupSlot>,
    val entries: List<BackupEntry>,
    val timerMinutes: Int,
    val practiceType: String,
    val dailyGoal: Int,
    /** Malas from before the app. */
    val malaOffset: Int,
    /** As in `PracticeEntity`, like [looseMantras] and [mantraGoal]. Files of earlier versions have none of them. */
    val mantraOrder: Int? = null,
    val looseMantras: Int = 0,
    val mantraGoal: Int? = null,
    /** As in `PracticeEntity`. An app without it reads such a practice as one to be done once a day. */
    val weeklyGoal: Int? = null,
)

/** Files of earlier versions may also have a length for it, which is not read any more. */
@Serializable
data class BackupSlot(
    val id: Long,
    val minuteOfDay: Int,
    val enabled: Boolean,
)

/**
 * [slotId] is `null` for a practice saved without a reminder time, and negative for an extra sitting or extra
 * malas (`EntryWriter.addExtra`, `addMalas`). Malas have no time, only their day. [minuteOfDay] is the reminder time
 * when it was answered; without it the slot's own time is taken.
 */
@Serializable
data class BackupEntry(
    val date: String,
    val slotId: Long?,
    val status: String,
    val value: Int? = null,
    val answeredAt: String,
    val source: String,
    val minutes: Int? = null,
    val minuteOfDay: Int? = null,
    /** As in `EntryEntity`. Files of earlier versions do not have it. */
    val note: String? = null,
)
