package hu.repassylaszlo.tawa.desktop

import com.sun.jna.Native
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinDef.HWND
import com.sun.jna.platform.win32.WinDef.RECT
import com.sun.jna.platform.win32.WinUser
import com.sun.jna.ptr.IntByReference
import com.sun.jna.win32.StdCallLibrary
import hu.repassylaszlo.tawa.core.ui.platform.isLinux
import java.awt.Rectangle

private const val QUNS_BUSY = 2
private const val QUNS_RUNNING_D3D_FULL_SCREEN = 3
private const val QUNS_PRESENTATION_MODE = 4
private const val DWMWA_CLOAKED = 14
private const val WS_EX_TRANSPARENT = 0x20
private const val WS_EX_TOOLWINDOW = 0x80
private const val WS_EX_NOACTIVATE = 0x08000000
private const val CLASS_NAME_LENGTH = 256

/** The desktop itself, which covers every screen. */
private val SHELL_CLASSES = setOf("Progman", "WorkerW", "Shell_TrayWnd", "Shell_SecondaryTrayWnd")

@Suppress("FunctionName", "FunctionNaming")
private interface Shell : StdCallLibrary {
    fun SHQueryUserNotificationState(state: IntByReference): Int

    companion object {
        val INSTANCE: Shell by lazy { Native.load("shell32", Shell::class.java) }
    }
}

@Suppress("FunctionName", "FunctionNaming")
internal interface Dwm : StdCallLibrary {
    fun DwmGetWindowAttribute(window: HWND, attribute: Int, value: IntByReference, size: Int): Int

    fun DwmSetWindowAttribute(window: HWND, attribute: Int, value: IntByReference, size: Int): Int

    companion object {
        val INSTANCE: Dwm by lazy { Native.load("dwmapi", Dwm::class.java) }
    }
}

/** A window someone can see; [framed] ones with a title bar are only maximized, however large. */
data class DeskWindow(val bounds: Rectangle, val framed: Boolean)

/**
 * Whether something is shown full screen on any of the [monitors]: slides, a film, a game. [windows] are given from
 * the front to the back, and only the one in front of a monitor's centre counts, not what it hides.
 */
fun coversAMonitor(windows: List<DeskWindow>, monitors: List<Rectangle>): Boolean = monitors.any { monitor ->
    val front = windows.firstOrNull { it.bounds.contains(monitor.centerX, monitor.centerY) }
    front != null && !front.framed && front.bounds.contains(monitor)
}

/**
 * Whether a pop-up would now appear over a presentation. Windows itself only looks at the active window, which is not
 * the slides when they are on the projector and the presenter's view is on the PC.
 */
fun isPresenting(): Boolean {
    if (isLinux) return isPresentingOnLinux()
    val state = IntByReference()
    val known = Shell.INSTANCE.SHQueryUserNotificationState(state) == 0
    if (known && state.value in setOf(QUNS_BUSY, QUNS_RUNNING_D3D_FULL_SCREEN, QUNS_PRESENTATION_MODE)) return true
    return coversAMonitor(visibleWindows(), monitors())
}

private fun monitors(): List<Rectangle> {
    val found = mutableListOf<Rectangle>()
    User32.INSTANCE.EnumDisplayMonitors(
        null,
        null,
        { monitor, _, _, _ ->
            val info = WinUser.MONITORINFO()
            if (User32.INSTANCE.GetMonitorInfo(monitor, info).booleanValue()) found += info.rcMonitor.toRectangle()
            1
        },
        null,
    )
    return found
}

private fun visibleWindows(): List<DeskWindow> {
    val found = mutableListOf<DeskWindow>()
    User32.INSTANCE.EnumWindows(
        { window, _ ->
            if (isSeen(window)) {
                val bounds = RECT()
                User32.INSTANCE.GetWindowRect(window, bounds)
                val style = User32.INSTANCE.GetWindowLong(window, WinUser.GWL_STYLE)
                found += DeskWindow(bounds.toRectangle(), framed = style and WinUser.WS_CAPTION == WinUser.WS_CAPTION)
            }
            true
        },
        null,
    )
    return found
}

/** Leaves out the desktop, the windows of other virtual desktops, and the see-through overlays of some programs. */
private fun isSeen(window: HWND): Boolean {
    val user = User32.INSTANCE
    val style = user.GetWindowLong(window, WinUser.GWL_EXSTYLE)
    val overlay = style and (WS_EX_TRANSPARENT or WS_EX_TOOLWINDOW or WS_EX_NOACTIVATE) != 0
    return user.IsWindowVisible(window) && !overlay && !isCloaked(window) && className(window) !in SHELL_CLASSES
}

private fun isCloaked(window: HWND): Boolean {
    val cloaked = IntByReference()
    Dwm.INSTANCE.DwmGetWindowAttribute(window, DWMWA_CLOAKED, cloaked, Int.SIZE_BYTES)
    return cloaked.value != 0
}

private fun className(window: HWND): String {
    val name = CharArray(CLASS_NAME_LENGTH)
    User32.INSTANCE.GetClassName(window, name, CLASS_NAME_LENGTH)
    return Native.toString(name)
}

private fun RECT.toRectangle() = Rectangle(left, top, right - left, bottom - top)
