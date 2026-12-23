package hu.repassylaszlo.tawa.desktop

import com.sun.jna.platform.win32.Advapi32Util
import com.sun.jna.platform.win32.Win32Exception
import com.sun.jna.platform.win32.WinReg.HKEY_CURRENT_USER

private const val RUN_KEY = "Software\\Microsoft\\Windows\\CurrentVersion\\Run"

/** The installer removes the value of this name too. */
private const val VALUE_NAME = "Tawa"

/** Started with Windows, the app stays in the tray. */
const val TRAY_ARGUMENT = "--tray"

/** The start with Windows, of this user only. */
class Autostart(folder: DataFolder) {
    /** `null` for a trial run and for one without Tawa.exe, which must not change what Windows starts. */
    private val command: String? = System.getProperty("jpackage.app-path")
        ?.takeUnless { folder.isTrial }
        ?.let { "\"$it\" $TRAY_ARGUMENT" }

    val isAvailable: Boolean = command != null

    fun isOn(): Boolean = isAvailable && stored() != null

    fun set(on: Boolean) {
        val command = command ?: return
        try {
            if (on) {
                Advapi32Util.registrySetStringValue(HKEY_CURRENT_USER, RUN_KEY, VALUE_NAME, command)
            } else if (stored() != null) {
                Advapi32Util.registryDeleteValue(HKEY_CURRENT_USER, RUN_KEY, VALUE_NAME)
            }
        } catch (_: Win32Exception) {
            // Forbidden by the administrator: the switch shows what is stored, so it stays as it was.
            return
        }
    }

    /** The app may have been moved since the switch was turned on. */
    fun refresh() {
        if (isOn() && stored() != command) set(true)
    }

    private fun stored(): String? =
        if (Advapi32Util.registryValueExists(HKEY_CURRENT_USER, RUN_KEY, VALUE_NAME)) {
            Advapi32Util.registryGetStringValue(HKEY_CURRENT_USER, RUN_KEY, VALUE_NAME)
        } else {
            null
        }
}
