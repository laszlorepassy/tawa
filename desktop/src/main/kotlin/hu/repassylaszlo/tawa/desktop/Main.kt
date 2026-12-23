package hu.repassylaszlo.tawa.desktop

import com.sun.jna.Native
import com.sun.jna.win32.StdCallLibrary
import hu.repassylaszlo.tawa.core.time.SystemTimeProvider
import hu.repassylaszlo.tawa.core.ui.platform.isLinux
import java.io.PrintWriter
import java.io.StringWriter
import java.time.format.DateTimeFormatter

private const val QUIT_ARGUMENT = "--quit"
private const val ANY_PROCESS = -1

@Suppress("FunctionName", "FunctionNaming")
private interface Foreground : StdCallLibrary {
    fun AllowSetForegroundWindow(processId: Int): Boolean
}

/**
 * `--tray` starts without a window, as the start at login does; `--quit` closes the running app, for the installer. A
 * second start only opens the window of the first.
 */
fun main(args: Array<String>) {
    val folder = DataFolder.find()
    if (QUIT_ARGUMENT in args) {
        SingleInstance.quitRunning(folder)
        return
    }
    val inTray = TRAY_ARGUMENT in args
    val instance = SingleInstance.claim(folder)
    if (instance == null) {
        // Windows lets only the program the user has just started put a window in front, unless that passes it on.
        if (!isLinux) Native.load("user32", Foreground::class.java).AllowSetForegroundWindow(ANY_PROCESS)
        SingleInstance.send(folder, if (inTray) Request.STAY else Request.SHOW)
        return
    }
    logCrashes(folder)
    runDesktop(folder, instance, inTray)
}

/** There is no console to read an error from. */
private fun logCrashes(folder: DataFolder) {
    val time = SystemTimeProvider()
    Thread.setDefaultUncaughtExceptionHandler { _, error ->
        val trace = StringWriter().also { error.printStackTrace(PrintWriter(it)) }
        val now = time.now().atZone(time.zone()).format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)
        folder.resolve("errors.log").appendText("$now $trace\n")
    }
}
