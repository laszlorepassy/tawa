package hu.repassylaszlo.tawa.desktop

import java.io.File
import java.io.IOException

private const val ENTRY = "[Desktop Entry]"
private const val EXEC = "Exec="

/** The path of the AppImage that is running; set by AppRun. */
const val APP_IMAGE_PROPERTY = "tawa.appimage"

/** What desktops write into the file when it is switched off in their own settings. */
private val SWITCHED_OFF = setOf("Hidden=true", "X-GNOME-Autostart-enabled=false")

/** The start at login on Linux: a file that every desktop reads (the XDG Autostart specification). */
class XdgAutostart(private val file: File, appImage: String?) : AutostartEntry {
    override val command: String? = appImage?.takeIf { it.isNotBlank() }?.let { "${quoted(it)} $TRAY_ARGUMENT" }

    override fun stored(): String? = try {
        val lines = file.takeIf { it.exists() }?.readLines().orEmpty().map { it.trim() }
        lines.firstOrNull { it.startsWith(EXEC) }?.removePrefix(EXEC)?.takeUnless { lines.any(SWITCHED_OFF::contains) }
    } catch (_: IOException) {
        null
    }

    override fun store(command: String) {
        try {
            file.parentFile.mkdirs()
            file.writeText("$ENTRY\nType=Application\nName=Tawa\n$EXEC$command\nTerminal=false\n")
        } catch (_: IOException) {
            // Not writable: the switch shows what is stored, so it stays as it was.
            return
        }
    }

    override fun remove() {
        file.delete()
    }

    companion object {
        fun ofThisUser() = XdgAutostart(
            xdgFolder("XDG_CONFIG_HOME", ".config").resolve("autostart/tawa.desktop"),
            System.getProperty(APP_IMAGE_PROPERTY),
        )

        /** As the Desktop Entry specification wants it: quoted for the command, then escaped once more as a text. */
        private fun quoted(path: String): String {
            val argument = path.replace(Regex("[\"`$\\\\]")) { "\\${it.value}" }.replace("%", "%%")
            return "\"$argument\"".replace("\\", "\\\\")
        }
    }
}
