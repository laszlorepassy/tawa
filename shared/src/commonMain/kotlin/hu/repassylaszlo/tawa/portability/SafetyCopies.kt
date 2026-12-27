package hu.repassylaszlo.tawa.portability

import hu.repassylaszlo.tawa.core.ui.platform.PickedFile
import javax.inject.Inject
import kotlinx.datetime.LocalDateTime

private const val KEPT_COPIES = 3

/** What the last import replaced, and when. */
class SafetyCopy(val savedAt: LocalDateTime, val file: PickedFile)

/** Copies of the data as it was before each import. An import can be undone with them even much later. */
class SafetyCopies @Inject constructor(places: BackupPlaces) {
    private val folder = places.own

    /** `false` if it could not be written. */
    fun keep(name: String, backup: String): Boolean {
        if (folder.write(name, backup) == null) return false
        folder.names().dropLast(KEPT_COPIES).forEach(folder::delete)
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
