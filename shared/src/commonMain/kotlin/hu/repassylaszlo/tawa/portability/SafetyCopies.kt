package hu.repassylaszlo.tawa.portability

import hu.repassylaszlo.tawa.core.ui.platform.PickedFile
import kotlinx.datetime.LocalDateTime

private const val KEPT_COPIES = 3

/** What the last import replaced, and when. */
class SafetyCopy(val savedAt: LocalDateTime, val file: PickedFile)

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
        val inChosen = alsoInChosen && chosenFolder()?.write(name, backup) != null
        if (folder.write(name, backup) == null) return inChosen
        folder.names().dropLast(KEPT_COPIES).forEach { folder.delete(it) }
        return true
    }

    fun latest(): SafetyCopy? = folder.names().reversed().firstNotNullOfOrNull { name ->
        backupTime(name)?.let { SafetyCopy(it, CopyFile(name)) }
    }

    private inner class CopyFile(private val name: String) : PickedFile {
        override suspend fun read(): String? = folder.read(name)

        override suspend fun write(text: String): Boolean = folder.write(name, text) != null
    }
}
