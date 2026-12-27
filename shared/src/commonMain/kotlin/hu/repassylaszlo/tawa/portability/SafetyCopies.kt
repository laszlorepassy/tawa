package hu.repassylaszlo.tawa.portability

import hu.repassylaszlo.tawa.core.ui.platform.PickedFile
import kotlinx.datetime.LocalDateTime

private const val KEPT_COPIES = 3

/** How many copies that the browser keeps in the chosen folder: the newest ones. */
internal const val KEPT_CHOSEN_COPIES = 10

/**
 * The copies in the chosen folder get a name of their own. The weekly backups there are named as the backups of the
 * export are, so a copy named like them could be taken for one, and deleted with it.
 */
private const val CHOSEN_COPY_PREFIX = "tawa-before-import-"
private val CHOSEN_COPY_NAME = Regex("""tawa-before-import-\d{8}-\d{6}\.json""")

/** The name in the chosen folder of the copy that [name] names in the app's own data. */
internal fun chosenCopyName(name: String): String = CHOSEN_COPY_PREFIX + name.removePrefix(FILENAME_START)

/** When the copy in the chosen folder was made; `null` for any name that is not exactly the app's. */
internal fun chosenCopyTime(name: String): LocalDateTime? =
    if (CHOSEN_COPY_NAME.matches(name)) backupTime(FILENAME_START + name.removePrefix(CHOSEN_COPY_PREFIX)) else null

/** Whether [name] is one of the copies the app keeps in the chosen folder, and nothing else. */
internal fun isChosenCopy(name: String): Boolean = chosenCopyTime(name) != null

/** The copies in the chosen folder past the newest [KEPT_CHOSEN_COPIES], oldest first. Other files are never among them. */
internal fun chosenCopiesToRemove(names: List<String>): List<String> =
    names.filter(::isChosenCopy).sorted().dropLast(KEPT_CHOSEN_COPIES)

/** The copies in the app's own data to delete once a new one is stored: the oldest past the newest [KEPT_COPIES]. */
internal fun ownCopiesToRemove(names: List<String>): List<String> = names.sorted().dropLast(KEPT_COPIES)

/**
 * The copies to delete when there is no room for a new one, oldest first: all but the newest, which is the last good
 * copy. The caller deletes them one at a time and tries again after each, so that no more is deleted than needed.
 */
internal fun ownCopiesToRemoveForRoom(names: List<String>): List<String> = names.sorted().dropLast(1)

/** What the last import replaced, and when. */
class SafetyCopy(val savedAt: LocalDateTime, val file: PickedFile)

/** A copy in the chosen folder, which the Backup screen lists and can delete. */
class ChosenCopy(val name: String, val savedAt: LocalDateTime)

/**
 * Copies of the data as it was before each import. An import can be undone with them even much later.
 * [chosenFolder] is the folder of the weekly backup, `null` when there is none; it gets a copy only where
 * [BackupPlaces.importCopyInChosenFolder] says so.
 */
class SafetyCopies(
    places: BackupPlaces,
    private val chosenFolder: suspend () -> BackupFolder? = { null },
) {
    private val folder = places.own
    private val alsoInChosen = places.importCopyInChosenFolder

    /** `false` if it could not be written, neither to the app's own data nor to the chosen folder. */
    suspend fun keep(name: String, backup: String): Boolean {
        val inChosen = alsoInChosen && keepInChosen(chosenCopyName(name), backup)
        if (!writeOwn(name, backup)) return inChosen
        ownCopiesToRemove(folder.names()).forEach { folder.delete(it) }
        return true
    }

    /**
     * Stores the copy in the app's own data. Where the browser has no room, the oldest copies are deleted one at a time,
     * each time followed by another try, and the newest one stays until the new copy is stored. A full browser thus
     * never blocks every later import: the copies make room for the next one.
     */
    private suspend fun writeOwn(name: String, backup: String): Boolean {
        if (folder.write(name, backup) != null) return true
        for (old in ownCopiesToRemoveForRoom(folder.names())) {
            folder.delete(old)
            if (folder.write(name, backup) != null) return true
        }
        return false
    }

    /** Writes the copy into the chosen folder, then deletes the older copies of the app's name past the newest ones. */
    private suspend fun keepInChosen(name: String, backup: String): Boolean {
        val chosen = chosenFolder() ?: return false
        if (chosen.write(name, backup) == null) return false
        chosenCopiesToRemove(chosen.list()).forEach { chosen.delete(it) }
        return true
    }

    /** The copies in the chosen folder, newest first, at most [KEPT_CHOSEN_COPIES]; none where the folder cannot be listed. */
    suspend fun chosenCopies(): List<ChosenCopy> {
        if (!alsoInChosen) return emptyList()
        val chosen = chosenFolder() ?: return emptyList()
        return chosen.list().filter(::isChosenCopy).sortedDescending().take(KEPT_CHOSEN_COPIES).mapNotNull { name ->
            chosenCopyTime(name)?.let { ChosenCopy(name, it) }
        }
    }

    /** Deletes one copy from the chosen folder, but only if it is one of the app's copies. */
    suspend fun deleteChosen(name: String) {
        if (alsoInChosen && isChosenCopy(name)) chosenFolder()?.delete(name)
    }

    fun latest(): SafetyCopy? = folder.names().reversed().firstNotNullOfOrNull { name ->
        backupTime(name)?.let { SafetyCopy(it, CopyFile(name)) }
    }

    private inner class CopyFile(private val name: String) : PickedFile {
        override suspend fun read(): String? = folder.read(name)

        override suspend fun write(text: String): Boolean = folder.write(name, text) != null
    }
}
