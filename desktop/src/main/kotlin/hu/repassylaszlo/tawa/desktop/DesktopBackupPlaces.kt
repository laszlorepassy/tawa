package hu.repassylaszlo.tawa.desktop

import hu.repassylaszlo.tawa.core.ui.platform.isLinux
import hu.repassylaszlo.tawa.portability.BackupFolder
import hu.repassylaszlo.tawa.portability.BackupPlaces
import hu.repassylaszlo.tawa.portability.DiskBackupFolder
import java.io.File
import javax.swing.filechooser.FileSystemView

/** Plain folders, known by their paths. */
class DesktopBackupPlaces(folder: DataFolder) : BackupPlaces {
    // A trial run, and a test, writes nothing into the user's documents.
    override val standard: String =
        (if (folder.isTrial) folder.resolve("weekly-backups") else documents().resolve("Tawa backups")).path

    override val own = DiskBackupFolder(folder.resolve("before-import"))

    override fun open(address: String): BackupFolder = DiskBackupFolder(File(address))

    override suspend fun nameOf(address: String): String = address

    override suspend fun keep(address: String) = Unit

    override suspend fun forget(address: String) = Unit
}

/** Where Windows says the documents are, which may be a synced folder; on Linux the usual one, or the home folder. */
private fun documents(): File {
    if (!isLinux) return FileSystemView.getFileSystemView().defaultDirectory
    val home = File(System.getProperty("user.home"))
    return home.resolve("Documents").takeIf { it.isDirectory } ?: home
}
