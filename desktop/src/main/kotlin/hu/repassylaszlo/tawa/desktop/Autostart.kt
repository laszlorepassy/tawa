package hu.repassylaszlo.tawa.desktop

import com.sun.jna.platform.win32.Advapi32Util
import com.sun.jna.platform.win32.Win32Exception
import com.sun.jna.platform.win32.WinReg.HKEY_CURRENT_USER
import hu.repassylaszlo.tawa.core.ui.platform.isLinux

private const val RUN_KEY = "Software\\Microsoft\\Windows\\CurrentVersion\\Run"

/** The installer removes the value of this name too. */
private const val VALUE_NAME = "Tawa"

/** Started with the system, the app stays in the tray. */
const val TRAY_ARGUMENT = "--tray"

/** Where the system keeps what it starts for this user. */
interface AutostartEntry {
    /** `null` when this copy of the app cannot be started so. */
    val command: String?

    /** The command that is there now, if it is switched on. */
    fun stored(): String?

    fun store(command: String)

    fun remove()
}

/** The start with the system, of this user only. */
class Autostart(
    folder: DataFolder,
    private val entry: AutostartEntry = if (isLinux) XdgAutostart.ofThisUser() else RunKey,
) {
    /** `null` also for a trial run, which must not change what the system starts. */
    private val command: String? = entry.command?.takeUnless { folder.isTrial }

    val isAvailable: Boolean = command != null

    fun isOn(): Boolean = isAvailable && entry.stored() != null

    fun set(on: Boolean) {
        val command = command ?: return
        if (on) entry.store(command) else entry.remove()
    }

    /** The app may have been moved since the switch was turned on. */
    fun refresh() {
        if (isOn() && entry.stored() != command) set(true)
    }
}

private object RunKey : AutostartEntry {
    /** Without Tawa.exe there is nothing to start. */
    override val command: String? = System.getProperty("jpackage.app-path")?.let { "\"$it\" $TRAY_ARGUMENT" }

    override fun stored(): String? =
        if (Advapi32Util.registryValueExists(HKEY_CURRENT_USER, RUN_KEY, VALUE_NAME)) {
            Advapi32Util.registryGetStringValue(HKEY_CURRENT_USER, RUN_KEY, VALUE_NAME)
        } else {
            null
        }

    override fun store(command: String) = unlessForbidden {
        Advapi32Util.registrySetStringValue(HKEY_CURRENT_USER, RUN_KEY, VALUE_NAME, command)
    }

    override fun remove() = unlessForbidden {
        if (stored() != null) Advapi32Util.registryDeleteValue(HKEY_CURRENT_USER, RUN_KEY, VALUE_NAME)
    }

    private fun unlessForbidden(change: () -> Unit) {
        try {
            change()
        } catch (_: Win32Exception) {
            // Forbidden by the administrator: the switch shows what is stored, so it stays as it was.
            return
        }
    }
}
