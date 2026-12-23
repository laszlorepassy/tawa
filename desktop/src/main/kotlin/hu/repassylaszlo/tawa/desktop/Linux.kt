package hu.repassylaszlo.tawa.desktop

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.UriHandler
import java.io.File
import java.io.IOException

/** Longer than the time between two calls of [keepAwake]. */
private const val INHIBIT_SECONDS = "40"

private const val REPLY_MILLIS = 1000

/** Of the portal's setting: 1 is dark, 2 is light, 0 is neither. */
private const val DARK = "uint32 1"

/** One of the user's folders by the XDG Base Directory specification, which ignores a relative path. */
fun xdgFolder(variable: String, standard: String): File =
    System.getenv(variable)?.let(::File)?.takeIf { it.isAbsolute }
        ?: File(System.getProperty("user.home")).resolve(standard)

/** Linux has no one call for this. GNOME has its own command; xdg-screensaver knows the other desktops. */
fun keepLinuxAwake() {
    val isGnome = "GNOME" in System.getenv("XDG_CURRENT_DESKTOP").orEmpty().split(":")
    if (isGnome) {
        start("gnome-session-inhibit", "--inhibit", "idle", "--reason", "Tawa", "sleep", INHIBIT_SECONDS)
    } else {
        start("xdg-screensaver", "reset")
    }
}

/** Java opens links on Linux only where the libraries of GNOME are. */
object XdgUriHandler : UriHandler {
    override fun openUri(uri: String) = start("xdg-open", uri)
}

/**
 * Whether the desktop is set to dark. Compose asks for it through a library most systems only have under another name,
 * so it gets no answer there.
 */
object LinuxTheme {
    var isDark by mutableStateOf(false)
        private set

    /** Asks the desktop portal, which GNOME, KDE and others have. Without an answer the look stays as it was. */
    fun refresh() {
        try {
            val asking = ProcessBuilder(
                "dbus-send", "--session", "--print-reply=literal", "--reply-timeout=$REPLY_MILLIS",
                "--dest=org.freedesktop.portal.Desktop", "/org/freedesktop/portal/desktop",
                "org.freedesktop.portal.Settings.Read", "string:org.freedesktop.appearance", "string:color-scheme",
            ).redirectError(ProcessBuilder.Redirect.DISCARD).start()
            val answer = asking.inputStream.bufferedReader().use { it.readText() }.trim()
            if (asking.waitFor() == 0) isDark = answer.endsWith(DARK)
        } catch (_: IOException) {
            return
        }
    }
}

private fun start(vararg command: String) {
    try {
        ProcessBuilder(*command)
            .redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .redirectError(ProcessBuilder.Redirect.DISCARD)
            .start()
    } catch (_: IOException) {
        // This system does not have it.
        return
    }
}
