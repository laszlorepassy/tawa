package hu.repassylaszlo.tawa.desktop

import com.sun.jna.NativeLong
import com.sun.jna.platform.unix.X11
import com.sun.jna.ptr.IntByReference
import com.sun.jna.ptr.NativeLongByReference
import com.sun.jna.ptr.PointerByReference
import java.awt.Point
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay

private const val PROPERTY_LENGTH = 256L
private const val MAX_DEPTH = 4
private const val LOOK_MILLIS = 50L
private const val SEARCH_EVERY = 20

/**
 * The clicks of KDE on the tray icon. Its bridge to the old kind of icons sends them to the outer window of the icon,
 * which Java does not listen to, so they are lost: this listens there, until cancelled. Other desktops click the inner
 * window, and Java hears that itself.
 *
 * [onClick] gets the button and the place of the click on the screen, in pixels.
 */
suspend fun followXEmbedClicks(onClick: (button: Int, at: Point) -> Unit) {
    val x11 = X11.INSTANCE
    val display = x11.XOpenDisplay(null) ?: return
    try {
        // The class Java gives to our windows: the icon of another Java program is not to be listened to.
        val ours = object {}.javaClass.packageName.replace('.', '-') + "-MainKt"
        val mask = NativeLong((X11.ButtonPressMask or X11.ButtonReleaseMask or X11.StructureNotifyMask).toLong())
        val event = X11.XEvent()
        var frame: X11.Window? = null
        var looks = 0
        while (true) {
            // The icon is docked some time after it is added, and again when the panel restarts.
            if (frame == null && looks++ % SEARCH_EVERY == 0) {
                frame = dock(x11, display, ours, mask)
            }
            if (takeEvents(x11, display, event, onClick)) frame = null
            delay(LOOK_MILLIS.milliseconds)
        }
    } finally {
        x11.XCloseDisplay(display)
    }
}

/** The outer window of our icon, listened to from now on; `null` if it is not docked. */
private fun dock(x11: X11, display: X11.Display, ours: String, mask: NativeLong): X11.Window? {
    val frame = findFrame(x11, display, x11.XDefaultRootWindow(display), ours, 0)
    frame?.let { x11.XSelectInput(display, it, mask) }
    x11.XFlush(display)
    return frame
}

/** Takes the events that wait; `true` if the icon was destroyed. */
private fun takeEvents(
    x11: X11,
    display: X11.Display,
    event: X11.XEvent,
    onClick: (button: Int, at: Point) -> Unit,
): Boolean {
    var isDestroyed = false
    while (x11.XPending(display) > 0) {
        x11.XNextEvent(display, event)
        when (event.type) {
            X11.ButtonRelease -> {
                event.setType(X11.XButtonEvent::class.java)
                event.read()
                onClick(event.xbutton.button, Point(event.xbutton.x_root, event.xbutton.y_root))
            }

            X11.DestroyNotify -> isDestroyed = true
        }
    }
    return isDestroyed
}

private fun findFrame(x11: X11, display: X11.Display, window: X11.Window, ours: String, depth: Int): X11.Window? {
    val isOurFrame = text(x11, display, window, "WM_NAME") == listOf("JavaEmbeddedFrame") &&
        ours in text(x11, display, window, "WM_CLASS")
    if (isOurFrame) return window
    return if (depth == MAX_DEPTH) {
        null
    } else {
        childrenOf(x11, display, window).firstNotNullOfOrNull { findFrame(x11, display, it, ours, depth + 1) }
    }
}

private fun childrenOf(x11: X11, display: X11.Display, window: X11.Window): List<X11.Window> {
    val root = X11.WindowByReference()
    val parent = X11.WindowByReference()
    val children = PointerByReference()
    val count = IntByReference()
    val isRead = x11.XQueryTree(display, window, root, parent, children, count) != 0
    val list = children.value.takeIf { isRead } ?: return emptyList()
    val ids = (0 until count.value).map { X11.Window(list.getNativeLong(it.toLong() * NativeLong.SIZE).toLong()) }
    x11.XFree(list)
    return ids
}

/** The strings of a property of a window. */
private fun text(x11: X11, display: X11.Display, window: X11.Window, property: String): List<String> {
    val type = X11.AtomByReference()
    val format = IntByReference()
    val items = NativeLongByReference()
    val rest = NativeLongByReference()
    val value = PointerByReference()
    val result = x11.XGetWindowProperty(
        display, window, x11.XInternAtom(display, property, false), NativeLong(0), NativeLong(PROPERTY_LENGTH),
        false, X11.Atom(X11.AnyPropertyType.toLong()), type, format, items, rest, value,
    )
    val data = value.value
    if (result != X11.Success || data == null) return emptyList()
    val bytes = data.getByteArray(0, items.value.toInt())
    x11.XFree(data)
    return String(bytes).split('\u0000').filter { it.isNotEmpty() }
}
