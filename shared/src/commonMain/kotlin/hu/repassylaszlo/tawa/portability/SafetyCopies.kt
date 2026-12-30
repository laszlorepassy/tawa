package hu.repassylaszlo.tawa.portability

import hu.repassylaszlo.tawa.core.ui.platform.PickedFile
import kotlinx.datetime.LocalDateTime

private const val KEPT_COPIES = 3

/** The copies in the app's own data to delete once a new one is stored: the oldest past the newest [KEPT_COPIES]. */
internal fun ownCopiesToRemove(names: List<String>): List<String> = names.sorted().dropLast(KEPT_COPIES)

/**
 * The copies to delete when there is no room for a new one, oldest first: all but the newest, which is the last good
 * copy. The caller deletes them one at a time and tries again after each, so that no more is deleted than needed.
 */
internal fun ownCopiesToRemoveForRoom(names: List<String>): List<String> = names.sorted().dropLast(1)

/** What the last import replaced, and when. */
class SafetyCopy(val savedAt: LocalDateTime, val file: PickedFile)

/**
 * Copies of the data as it was before each import, kept in the app's own data. An import can be undone with them even
 * much later.
 */
class SafetyCopies(places: BackupPlaces) {
    private val folder = places.own

    /** `false` if it could not be written. */
    suspend fun keep(name: String, backup: String): Boolean {
        if (!writeOwn(name, backup)) return false
        ownCopiesToRemove(folder.names()).forEach { folder.delete(it) }
        return true
    }

    /**
     * Stores the copy in the app's own data. Where the browser has no room, the oldest copies are deleted one at a
     * time, each time followed by another try, and the newest one stays until the new copy is stored. A full browser
     * thus never blocks every later import: the copies make room for the next one.
     */
    private suspend fun writeOwn(name: String, backup: String): Boolean {
        if (folder.write(name, backup) != null) return true
        for (old in ownCopiesToRemoveForRoom(folder.names())) {
            folder.delete(old)
            if (folder.write(name, backup) != null) return true
        }
        return false
    }

    fun latest(): SafetyCopy? = folder.names().reversed().firstNotNullOfOrNull { name ->
        backupTime(name)?.let { SafetyCopy(it, CopyFile(name)) }
    }

    private inner class CopyFile(private val name: String) : PickedFile {
        override suspend fun read(): String? = folder.read(name)

        override suspend fun write(text: String): Boolean = folder.write(name, text) != null
    }
}
