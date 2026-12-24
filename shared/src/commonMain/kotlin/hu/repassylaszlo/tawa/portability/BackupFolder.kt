package hu.repassylaszlo.tawa.portability

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** A folder for backups. None of it throws: the folder may be gone, or no longer allowed. */
interface BackupFolder {
    /** Writes a whole file, and returns what [delete] knows it by; `null` if that failed. */
    fun write(name: String, text: String): String?

    fun delete(id: String)
}

/** Where backups can go on this device. */
interface BackupPlaces {
    /** In the app's own data, for the copies made before an import. */
    val own: DiskBackupFolder

    /** The folder picker gave this [address]. */
    fun open(address: String): BackupFolder

    /** What the user knows the folder by. */
    fun nameOf(address: String): String

    /** Asks the system to let the app write there from now on; [forget] gives that back. */
    fun keep(address: String)

    fun forget(address: String)
}

private const val UNFINISHED = ".part"

/** A folder on the disk; it is made when the first file is written. Its files are known by their names. */
class DiskBackupFolder(private val folder: File) : BackupFolder {
    /** The oldest first, as their names begin alike and go on with the date. */
    fun names(): List<String> = folder.list().orEmpty().filterNot { it.endsWith(UNFINISHED) }.sorted()

    fun read(name: String): String? = try {
        folder.resolve(name).readText()
    } catch (_: IOException) {
        null
    }

    /** Written beside it first, so a full disk leaves no half backup. */
    override fun write(name: String, text: String): String? {
        val unfinished = folder.resolve(name + UNFINISHED)
        return try {
            Files.createDirectories(folder.toPath())
            unfinished.writeText(text)
            Files.move(unfinished.toPath(), folder.resolve(name).toPath(), StandardCopyOption.REPLACE_EXISTING)
            name
        } catch (_: IOException) {
            unfinished.delete()
            null
        }
    }

    override fun delete(id: String) {
        folder.resolve(id).delete()
    }
}
