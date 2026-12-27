package hu.repassylaszlo.tawa.desktop

import com.sun.jna.platform.win32.Kernel32
import com.sun.jna.platform.win32.WinBase
import hu.repassylaszlo.tawa.core.ui.platform.isLinux
import hu.repassylaszlo.tawa.reminding.SittingDisk
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** Tells the system that the PC is in use, once. */
fun keepAwake() {
    if (isLinux) return keepLinuxAwake()
    Kernel32.INSTANCE.SetThreadExecutionState(WinBase.ES_SYSTEM_REQUIRED or WinBase.ES_DISPLAY_REQUIRED)
}

/** A small file for each text. */
class FileSittingDisk(private val folder: DataFolder) : SittingDisk {
    /** The clock of a sitting is that of the PC, which never starts anew. */
    override val boot: Int = 0

    override fun read(key: String): String? = file(key).takeIf { it.exists() }?.readText()

    override fun write(key: String, value: String?) {
        val file = file(key)
        if (value == null) {
            file.delete()
            return
        }
        // Never half written, even if the PC goes off now.
        val draft = folder.resolve("${file.name}.new")
        draft.writeText(value)
        Files.move(draft.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
    }

    private fun file(key: String) = folder.resolve("sitting-$key.json")
}
