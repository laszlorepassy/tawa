package hu.repassylaszlo.tawa.desktop

import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposeDialog
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindow
import com.sun.jna.Pointer
import com.sun.jna.platform.win32.WinDef.HWND
import com.sun.jna.ptr.IntByReference
import hu.repassylaszlo.tawa.core.ioDispatcher
import hu.repassylaszlo.tawa.core.ui.TextSize
import hu.repassylaszlo.tawa.core.ui.platform.isLinux
import kotlin.math.roundToInt
import kotlinx.coroutines.withContext
import java.awt.Color
import java.awt.Dialog
import java.awt.Dimension
import java.awt.GraphicsConfiguration
import java.awt.GraphicsEnvironment
import java.awt.Image
import java.awt.MouseInfo
import java.awt.Point
import java.awt.PopupMenu
import java.awt.Rectangle
import java.awt.SystemTray
import java.awt.Toolkit
import java.awt.TrayIcon
import java.awt.Window
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent
import java.awt.image.BufferedImage

private const val MENU_WIDTH = 288
private const val ROW_HEIGHT = 40
private const val ROWS = 3

/** Above the first row and below the last one, and the same on both sides of the divider. */
private const val MENU_PADDING = 6
private const val DIVIDER_HEIGHT = 1
private const val MENU_HEIGHT = ROWS * ROW_HEIGHT + 4 * MENU_PADDING + DIVIDER_HEIGHT

/** Java scales it to the size Windows or the Linux desktop asks for. */
private const val WINDOWS_ICON_SIZE = 16f
private const val LINUX_ICON_SIZE = 24

private const val DWMWA_WINDOW_CORNER_PREFERENCE = 33
private const val DWMWCP_ROUND = 2

data class TrayMenuActions(
    val onOpen: () -> Unit,
    val onPause: (Boolean) -> Unit,
    val onQuit: () -> Unit,
)

/**
 * The tray icon with a menu of our own: the one Java has is squeezed and takes no notice of the scale of the screen
 * or of the dark theme on Windows, and on KDE it does not even open.
 */
@Composable
fun MenuTray(
    icon: Painter,
    tooltip: String,
    paused: Boolean,
    textSize: Int,
    actions: TrayMenuActions,
    theme: @Composable (@Composable () -> Unit) -> Unit,
) {
    // The menu grows with larger text.
    val grown by rememberUpdatedState(maxOf(textSize, TextSize.STANDARD) / TextSize.STANDARD.toFloat())
    var place by remember { mutableStateOf<MenuPlace?>(null) }
    val open = {
        place = null
        actions.onOpen()
    }
    // The click of Linux says where the menu goes. A second right click closes it, should it not have got the keyboard.
    val click = { button: Int, at: Point ->
        when {
            button == MouseEvent.BUTTON1 -> open()
            button == MouseEvent.BUTTON3 && isLinux -> place = if (place == null) MenuPlace.atClick(at, grown) else null
        }
    }
    val trayIcon = remember {
        MenuTrayIcon(trayImage(icon)) { place = MenuPlace.atPointer(grown) }.apply {
            isImageAutoSize = true
            // The double click, and Enter on the icon.
            addActionListener { open() }
            addMouseListener(
                object : MouseAdapter() {
                    override fun mouseReleased(event: MouseEvent) = click(event.button, event.locationOnScreen)
                },
            )
        }
    }
    if (isLinux) {
        LaunchedEffect(Unit) {
            followXEmbedClicks { button, pixel ->
                val screen = GraphicsEnvironment.getLocalGraphicsEnvironment().defaultScreenDevice.defaultConfiguration
                val scale = screen.defaultTransform.scaleX
                click(button, Point((pixel.x / scale).toInt(), (pixel.y / scale).toInt()))
            }
        }
    }
    SideEffect { trayIcon.toolTip = tooltip }
    DisposableEffect(Unit) {
        SystemTray.getSystemTray().add(trayIcon)
        onDispose { SystemTray.getSystemTray().remove(trayIcon) }
    }
    place?.let { opened ->
        key(opened) {
            // The menu that closes may not be the one that is open by then.
            TrayMenuWindow(opened, paused, grown, actions, theme, onClose = { if (place === opened) place = null })
        }
    }
}

private fun trayImage(icon: Painter): Image {
    val screen = GraphicsEnvironment.getLocalGraphicsEnvironment().defaultScreenDevice.defaultConfiguration
    val density = Density(screen.defaultTransform.scaleX.toFloat())
    if (!isLinux) return icon.toAwtImage(density, LayoutDirection.Ltr, Size(WINDOWS_ICON_SIZE, WINDOWS_ICON_SIZE))
    val size = (LINUX_ICON_SIZE * density.density).roundToInt()
    val drawn = icon.toAwtImage(density, LayoutDirection.Ltr, Size(size.toFloat(), size.toFloat()))
    return withoutTransparency(drawn, size)
}

/**
 * The [image] as a full square, with the round corners filled in its own colour. The window Java draws a tray icon in
 * on Linux cannot be seen through: it is light grey, which showed in the corners on a dark panel.
 */
internal fun withoutTransparency(image: Image, size: Int): BufferedImage {
    val rounded = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
    rounded.createGraphics().apply { drawImage(image, 0, 0, size, size, null) }.dispose()
    val square = BufferedImage(size, size, BufferedImage.TYPE_INT_RGB)
    square.createGraphics().apply {
        // The middle of the upper edge is the background of the icon.
        color = Color(rounded.getRGB(size / 2, 1))
        fillRect(0, 0, size, size)
        drawImage(rounded, 0, 0, null)
    }.dispose()
    return square
}

/**
 * Java asks for the menu just when Windows wants it to be shown, whether by the mouse or by the keyboard. No event
 * says that of the keyboard.
 */
private class MenuTrayIcon(image: Image, private val onMenu: () -> Unit) : TrayIcon(image) {
    override fun getPopupMenu(): PopupMenu? {
        // On Linux the pointer may be over a window Java knows nothing of: the click says where it was.
        if (!isLinux) onMenu()
        return null
    }
}

private fun menuSize(grown: Float) =
    Dimension((MENU_WIDTH * grown).toInt(), MENU_HEIGHT + (ROWS * ROW_HEIGHT * (grown - 1)).toInt())

/** Where a menu opens. Not a data class: each opening is another one. */
private class MenuPlace(val screen: GraphicsConfiguration, val bounds: Rectangle) {
    companion object {
        fun atPointer(grown: Float): MenuPlace {
            val pointer = MouseInfo.getPointerInfo()
            if (pointer != null) return at(pointer.location, pointer.device.defaultConfiguration, grown)
            // On the very edge of a screen Java may not find it. The icons are in this corner by default.
            val screen = GraphicsEnvironment.getLocalGraphicsEnvironment().defaultScreenDevice.defaultConfiguration
            val corner = Point(screen.bounds.x + screen.bounds.width, screen.bounds.y + screen.bounds.height)
            return at(corner, screen, grown)
        }

        /** At the [point] of a click, on whichever screen that is. */
        fun atClick(point: Point, grown: Float): MenuPlace {
            val environment = GraphicsEnvironment.getLocalGraphicsEnvironment()
            val screen = environment.screenDevices.map { it.defaultConfiguration }.firstOrNull { point in it.bounds }
            return at(point, screen ?: environment.defaultScreenDevice.defaultConfiguration, grown)
        }

        /** All in the units of Java, which are scaled by the [screen]. */
        fun at(point: Point, screen: GraphicsConfiguration, grown: Float): MenuPlace {
            val whole = screen.bounds
            val taken = Toolkit.getDefaultToolkit().getScreenInsets(screen)
            val free = Rectangle(
                whole.x + taken.left,
                whole.y + taken.top,
                whole.width - taken.left - taken.right,
                whole.height - taken.top - taken.bottom,
            )
            return MenuPlace(screen, menuBounds(point, menuSize(grown), free))
        }
    }
}

/**
 * The place of a menu of this [size] opened at the [pointer]: above it and to the right, on the other side where there
 * is no room, and always within [free], the part of the screen without the taskbar.
 */
fun menuBounds(pointer: Point, size: Dimension, free: Rectangle): Rectangle {
    val right = free.x + free.width
    val bottom = free.y + free.height
    val x = if (pointer.x + size.width <= right) pointer.x else pointer.x - size.width
    val y = if (pointer.y - size.height >= free.y) pointer.y - size.height else pointer.y
    return Rectangle(
        x.coerceAtMost(right - size.width).coerceAtLeast(free.x),
        y.coerceAtMost(bottom - size.height).coerceAtLeast(free.y),
        size.width,
        size.height,
    )
}

/** Closes on Esc, and when a click elsewhere takes the keyboard from it. */
@Composable
private fun TrayMenuWindow(
    place: MenuPlace,
    paused: Boolean,
    grown: Float,
    actions: TrayMenuActions,
    theme: @Composable (@Composable () -> Unit) -> Unit,
    onClose: () -> Unit,
) {
    DialogWindow(
        onPreviewKeyEvent = { event ->
            val isEscape = event.type == KeyEventType.KeyDown && event.key == Key.Escape
            if (isEscape) onClose()
            isEscape
        },
        create = {
            ComposeDialog(
                owner = null,
                modalityType = Dialog.ModalityType.MODELESS,
                graphicsConfiguration = place.screen,
            ).apply {
                title = "Tawa"
                // Keeps it off the taskbar.
                type = Window.Type.UTILITY
                isUndecorated = true
                isResizable = false
                isAlwaysOnTop = true
                bounds = place.bounds
            }
        },
        dispose = ComposeDialog::dispose,
    ) {
        DisposableEffect(Unit) {
            val listener = object : WindowAdapter() {
                override fun windowLostFocus(event: WindowEvent) = onClose()
            }
            window.addWindowFocusListener(listener)
            onDispose { window.removeWindowFocusListener(listener) }
        }
        LaunchedEffect(Unit) {
            if (isLinux) withContext(ioDispatcher) { LinuxTheme.refresh() } else roundCorners(window)
            window.toFront()
            window.requestFocus()
        }
        theme {
            TrayMenuContent(
                paused,
                // First closed: an action may take a while.
                TrayMenuActions(
                    onOpen = { onClose(); actions.onOpen() },
                    onPause = { onClose(); actions.onPause(it) },
                    onQuit = { onClose(); actions.onQuit() },
                ),
                grown,
            )
        }
    }
}

/** With them Windows also gives the menu a thin border and a shadow, as its own menus have. */
private fun roundCorners(window: ComposeDialog) {
    val handle = HWND(Pointer(window.windowHandle))
    val round = IntByReference(DWMWCP_ROUND)
    Dwm.INSTANCE.DwmSetWindowAttribute(handle, DWMWA_WINDOW_CORNER_PREFERENCE, round, Int.SIZE_BYTES)
}

@Composable
fun TrayMenuContent(paused: Boolean, actions: TrayMenuActions, grown: Float = 1f) {
    val texts = ownTexts()
    val focus = LocalFocusManager.current
    val start = remember { FocusRequester() }
    LaunchedEffect(Unit) { start.requestFocus() }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(
            Modifier
                .onPreviewKeyEvent { event ->
                    val direction = when (event.key) {
                        Key.DirectionDown -> FocusDirection.Next
                        Key.DirectionUp -> FocusDirection.Previous
                        else -> null
                    }
                    if (direction != null && event.type == KeyEventType.KeyDown) focus.moveFocus(direction)
                    direction != null
                }
                // Nothing is chosen at first, but the arrows already work.
                .focusRequester(start)
                .focusable()
                .padding(vertical = MENU_PADDING.dp),
        ) {
            MenuRow(texts.open, grown, Modifier.clickable(role = Role.Button, onClick = actions.onOpen))
            MenuRow(
                texts.pause,
                grown,
                Modifier.toggleable(paused, role = Role.Checkbox, onValueChange = actions.onPause),
                isChecked = paused,
            )
            HorizontalDivider(Modifier.padding(vertical = MENU_PADDING.dp), DIVIDER_HEIGHT.dp)
            MenuRow(texts.quit, grown, Modifier.clickable(role = Role.Button, onClick = actions.onQuit))
        }
    }
}

@Composable
private fun MenuRow(text: String, grown: Float, action: Modifier, isChecked: Boolean = false) {
    Row(
        Modifier.fillMaxWidth().height((ROW_HEIGHT * grown).dp).then(action).padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(20.dp)) {
            // The row itself says whether it is on.
            if (isChecked) Icon(Icons.Default.Check, contentDescription = null)
        }
        Text(text, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
    }
}
