package hu.repassylaszlo.tawa.desktop

import hu.repassylaszlo.tawa.core.ui.platform.isLinux
import java.io.File

/** Names another folder, so that a trial run leaves the user's data and the system's settings alone. */
private const val FOLDER_VARIABLE = "TAWA_DATA_DIR"

/** Where the app keeps everything. */
class DataFolder(val file: File, val isTrial: Boolean) {
    init {
        file.mkdirs()
    }

    fun resolve(name: String): File = file.resolve(name)

    companion object {
        fun find(): DataFolder {
            val named = System.getenv(FOLDER_VARIABLE)?.takeIf { it.isNotBlank() }
            return DataFolder(named?.let(::File) ?: standard(), isTrial = named != null)
        }

        private fun standard(): File {
            if (isLinux) return xdgFolder("XDG_DATA_HOME", ".local/share").resolve("tawa")
            // Not in the roaming profile: a database must not be copied while it is open.
            val local = System.getenv("LOCALAPPDATA") ?: System.getProperty("user.home")
            return File("$local/Tawa")
        }
    }
}
