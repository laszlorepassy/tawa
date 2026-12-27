package hu.repassylaszlo.tawa.portability

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

private const val UNFINISHED = ".part"

/** A folder on the disk; it is made when the first file is written. Its files are known by their names. */
class DiskBackupFolder(private val folder: File) : OwnBackupFolder {
    override fun names(): List<String> = folder.list().orEmpty().filterNot { it.endsWith(UNFINISHED) }.sorted()

    override fun read(name: String): String? = try {
        folder.resolve(name).readText()
    } catch (_: IOException) {
        null
    }

    /** Written beside it first, so a full disk leaves no half backup. */
    override suspend fun write(name: String, text: String): String? {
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

    override suspend fun delete(id: String) {
        folder.resolve(id).delete()
    }
}
