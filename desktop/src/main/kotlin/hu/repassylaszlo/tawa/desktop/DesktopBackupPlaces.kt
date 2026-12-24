package hu.repassylaszlo.tawa.desktop

import hu.repassylaszlo.tawa.portability.BackupFolder
import hu.repassylaszlo.tawa.portability.BackupPlaces
import hu.repassylaszlo.tawa.portability.DiskBackupFolder
import java.io.File

/** Plain folders, known by their paths. */
class DesktopBackupPlaces(folder: DataFolder) : BackupPlaces {
    override val own = DiskBackupFolder(folder.resolve("before-import"))

    override fun open(address: String): BackupFolder = DiskBackupFolder(File(address))

    override fun nameOf(address: String): String = address

    override fun keep(address: String) = Unit

    override fun forget(address: String) = Unit
}
