package hu.repassylaszlo.tawa.desktop

import com.sun.jna.platform.win32.Advapi32Util
import com.sun.jna.platform.win32.WinReg.HKEY_CURRENT_USER
import hu.repassylaszlo.tawa.core.ui.platform.isLinux
import hu.repassylaszlo.tawa.core.ui.platform.runningBuild
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.farewell.Farewell
import hu.repassylaszlo.tawa.update.InstallResult
import hu.repassylaszlo.tawa.update.NoInstaller
import hu.repassylaszlo.tawa.update.UpdateInstaller
import java.io.File
import java.io.IOException
import java.nio.file.Files
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible

/** Written by the installer: see tawa.nsi. */
private const val UNINSTALL_KEY = "Software\\Microsoft\\Windows\\CurrentVersion\\Uninstall\\Tawa"
private const val FOLDER_NAME = "InstallLocation"

/**
 * Puts the AppImage `$1` in the place of `$2`, and starts that with the rest of the arguments. The new one closes the
 * running app itself: only one that can start takes the place of the old one, which is started again otherwise. It is
 * copied next to the old one first, because only a move within one disk happens in one step.
 */
private val REPLACE_APP_IMAGE = """
    new="${'$'}2.new"
    cp "${'$'}1" "${'$'}new" && chmod 755 "${'$'}new" && "${'$'}new" --quit && mv -f "${'$'}new" "${'$'}2" || rm -f "${'$'}new"
    shift
    exec "${'$'}@"
""".trimIndent()

/**
 * Only for a published build, and only for the copy that it would replace. A trial run must leave the installed app
 * alone.
 */
fun updateInstaller(folder: DataFolder): UpdateInstaller {
    if (folder.isTrial || runningBuild()?.time == null) return NoInstaller
    return if (isLinux) linuxInstaller() else windowsInstaller()
}

private fun windowsInstaller(): UpdateInstaller {
    val app = System.getProperty("jpackage.app-path")?.let { File(it).parentFile }
    if (app == null || app != installedFolder()) return NoInstaller
    return DesktopInstaller({ "Tawa-setup-$it.exe" }, ::windowsCommand)
}

private fun installedFolder(): File? =
    if (Advapi32Util.registryValueExists(HKEY_CURRENT_USER, UNINSTALL_KEY, FOLDER_NAME)) {
        File(Advapi32Util.registryGetStringValue(HKEY_CURRENT_USER, UNINSTALL_KEY, FOLDER_NAME))
    } else {
        null
    }

private fun linuxInstaller(): UpdateInstaller {
    val app = replaceableAppImage(System.getProperty(APP_IMAGE_PROPERTY)) ?: return NoInstaller
    return DesktopInstaller({ "Tawa-x86_64.AppImage" }) { file, byUser -> linuxCommand(file, app, byUser) }
}

/**
 * What the farewell of the last version offers on this copy. A trial run leaves the installed app alone, and a copy
 * that cannot be removed from inside it is only told how. [quit] closes the app, which the Linux removal ends with.
 */
internal fun desktopFarewell(folder: DataFolder, autostart: Autostart, quit: () -> Unit): Farewell {
    if (folder.isTrial) return Farewell(Str.farewell_warning_desktop, uninstall = null)
    return if (isLinux) linuxFarewell(autostart, quit) else windowsFarewell()
}

/** Only the installed copy: its own uninstaller closes the app and asks about the data, which is kept unless said. */
private fun windowsFarewell(): Farewell {
    val app = System.getProperty("jpackage.app-path")?.let { File(it).parentFile }
    if (app == null || app != installedFolder()) return Farewell(Str.farewell_warning_desktop, uninstall = null)
    val uninstaller = File(app, "uninstall.exe")
    return Farewell(Str.farewell_warning_desktop, uninstall = {
        try {
            // In the temporary folder, not in the one it removes.
            ProcessBuilder(uninstaller.path).directory(File(System.getProperty("java.io.tmpdir"))).start()
        } catch (_: IOException) {
            // A virus scanner may forbid it.
        }
    })
}

/** The start at login goes, then the AppImage itself, and the app closes: it has nothing left to start from. */
private fun linuxFarewell(autostart: Autostart, quit: () -> Unit): Farewell {
    val app = replaceableAppImage(System.getProperty(APP_IMAGE_PROPERTY))
        ?: return Farewell(Str.farewell_warning_desktop, uninstall = null)
    return Farewell(Str.farewell_warning_desktop, uninstall = {
        autostart.set(false)
        app.delete()
        quit()
    }, confirms = true)
}

/** `null` where the user may not write, for example if an administrator put it there for everyone. */
internal fun replaceableAppImage(path: String?): File? =
    path?.let(::File)?.takeIf { it.isFile && it.canWrite() && Files.isWritable(it.absoluteFile.parentFile.toPath()) }

/** `/S`: without a window. The installer closes the app, and starts it again even if it could not replace it. */
internal fun windowsCommand(file: File, byUser: Boolean): List<String> =
    listOf(file.path, "/S", if (byUser) "/RESTART=window" else "/RESTART=tray")

internal fun linuxCommand(file: File, app: File, byUser: Boolean): List<String> =
    listOf("/bin/sh", "-c", REPLACE_APP_IMAGE, "tawa", file.path, app.path) +
        if (byUser) emptyList() else listOf(TRAY_ARGUMENT)

/** Runs [command], which closes the app, replaces it and starts it again. */
private class DesktopInstaller(
    private val nameOf: (String) -> String,
    private val command: (File, Boolean) -> List<String>,
) : UpdateInstaller {
    override val isAvailable = true
    override val isAllowed = true
    override val isNetworkFree = true
    override val reopens = true

    override fun fileName(version: String) = nameOf(version)

    override fun askToAllow() = Unit

    @Suppress("InjectDispatcher")
    override suspend fun install(file: String, byUser: Boolean): InstallResult = runInterruptible(Dispatchers.IO) {
        val setup = File(file)
        try {
            ProcessBuilder(command(setup, byUser))
                .directory(setup.parentFile)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .redirectError(ProcessBuilder.Redirect.DISCARD)
                .start()
                .waitFor()
        } catch (_: IOException) {
            // A virus scanner may forbid it.
        }
        // The app is still here, so it was not replaced.
        InstallResult.FAILED
    }
}
