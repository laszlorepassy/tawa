package hu.repassylaszlo.tawa.desktop

import com.sun.jna.NativeLong
import com.sun.jna.platform.unix.X11
import com.sun.jna.ptr.IntByReference
import com.sun.jna.ptr.NativeLongByReference
import com.sun.jna.ptr.PointerByReference
import java.awt.Rectangle

/** `_NET_WM_DESKTOP` of a window that is on every virtual desktop. */
private const val EVERY_DESKTOP = 0xFFFFFFFFL
private const val LONGS = 32
private const val MOST_VALUES = 4096L

/**
 * [isPresenting] on Linux, from what the window manager tells every program (Extended Window Manager Hints). Under
 * Wayland only the windows of X11 programs are seen, so other full screen ones go unnoticed.
 */
fun isPresentingOnLinux(): Boolean {
    val x = X11.INSTANCE
    val display = x.XOpenDisplay(null) ?: return false
    val errors = IgnoredErrors(x, display)
    try {
        val windows = XWindows(x, display).visible()
        // A full screen window covers its monitor, so its own place is the monitor's.
        return coversAMonitor(windows, windows.filterNot { it.framed }.map { it.bounds })
    } finally {
        errors.close()
        x.XCloseDisplay(display)
    }
}

/** A window may close while it is being looked at. By default Xlib ends the program for that. */
private class IgnoredErrors(private val x: X11, private val display: X11.Display) : AutoCloseable {
    private var previous: X11.XErrorHandler? = null

    // Kept in a field: the native side alone does not keep it from the garbage collector.
    private val handler = X11.XErrorHandler { source, error ->
        if (source == display) 0 else previous?.apply(source, error) ?: 0
    }

    init {
        previous = x.XSetErrorHandler(handler)
    }

    override fun close() {
        x.XSync(display, false)
        x.XSetErrorHandler(previous)
    }
}

private class XWindows(private val x: X11, private val display: X11.Display) {
    private val root = x.XDefaultRootWindow(display)
    private val hidden = atom("_NET_WM_STATE_HIDDEN")
    private val fullScreen = atom("_NET_WM_STATE_FULLSCREEN")
    private val desktopType = atom("_NET_WM_WINDOW_TYPE_DESKTOP")

    /** From the front to the back, without the minimized ones and those of other virtual desktops. */
    fun visible(): List<DeskWindow> {
        val current = values(root, "_NET_CURRENT_DESKTOP").firstOrNull()
        return values(root, "_NET_CLIENT_LIST_STACKING").asReversed().map(X11::Window).mapNotNull { window ->
            val state = values(window, "_NET_WM_STATE")
            val desktop = values(window, "_NET_WM_DESKTOP").firstOrNull() ?: EVERY_DESKTOP
            val isHere = current == null || desktop == current || desktop == EVERY_DESKTOP
            val isSeen = isHere && hidden !in state && desktopType !in values(window, "_NET_WM_WINDOW_TYPE")
            if (isSeen) bounds(window)?.let { DeskWindow(it, framed = fullScreen !in state) } else null
        }
    }

    private fun bounds(window: X11.Window): Rectangle? {
        val width = IntByReference()
        val height = IntByReference()
        val left = IntByReference()
        val top = IntByReference()
        val unused = IntByReference()
        val other = X11.WindowByReference()
        val isKnown =
            x.XGetGeometry(display, window, other, unused, unused, width, height, unused, unused) != 0 &&
                x.XTranslateCoordinates(display, window, root, 0, 0, left, top, other)
        return if (isKnown) Rectangle(left.value, top.value, width.value, height.value) else null
    }

    private fun atom(name: String): Long = x.XInternAtom(display, name, false).toLong()

    /** The numbers in a property; none if the window does not have it. */
    private fun values(window: X11.Window, name: String): List<Long> {
        val format = IntByReference()
        val count = NativeLongByReference()
        val content = PointerByReference()
        x.XGetWindowProperty(
            display, window, X11.Atom(atom(name)), NativeLong(0), NativeLong(MOST_VALUES), false,
            X11.Atom(X11.AnyPropertyType.toLong()), X11.AtomByReference(), format, count, NativeLongByReference(),
            content,
        )
        val pointer = content.value ?: return emptyList()
        // Xlib gives 32-bit values as C longs, which are of 64 bits here; the upper half may be a sign.
        val found = if (format.value == LONGS) {
            pointer.getLongArray(0, count.value.toInt()).map { it and EVERY_DESKTOP }
        } else {
            emptyList()
        }
        x.XFree(pointer)
        return found
    }
}
