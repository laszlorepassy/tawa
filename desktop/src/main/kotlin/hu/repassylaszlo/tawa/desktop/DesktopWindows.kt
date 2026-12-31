package hu.repassylaszlo.tawa.desktop

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.isTraySupported
import androidx.compose.ui.window.rememberWindowState
import androidx.lifecycle.ViewModelStoreOwner
import hu.repassylaszlo.tawa.core.di.AppGraph
import hu.repassylaszlo.tawa.core.time.SystemTimeProvider
import hu.repassylaszlo.tawa.core.ui.AppFrame
import hu.repassylaszlo.tawa.core.ui.AppSettings
import hu.repassylaszlo.tawa.core.ui.ThemeChoice
import hu.repassylaszlo.tawa.core.ui.rememberAppViewModels
import hu.repassylaszlo.tawa.core.ui.platform.BackHandlers
import hu.repassylaszlo.tawa.core.ui.platform.isLinux
import hu.repassylaszlo.tawa.core.ui.text.AppLocale
import hu.repassylaszlo.tawa.core.ui.text.LocalTexts
import hu.repassylaszlo.tawa.core.ui.text.toJava
import hu.repassylaszlo.tawa.core.ui.ScaledText
import hu.repassylaszlo.tawa.core.ui.theme.ChosenTheme
import hu.repassylaszlo.tawa.farewell.Farewell
import hu.repassylaszlo.tawa.tracking.MalaCountDialog
import java.awt.Dimension
import java.awt.EventQueue
import java.awt.Frame
import java.awt.GraphicsEnvironment
import java.awt.Toolkit
import java.util.Locale
import javax.imageio.ImageIO
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext

/** The size of the window when it is not maximised, at most [FREE_SHARE] of the screen. */
private const val WIDTH = 1200
private const val HEIGHT = 800
private const val FREE_SHARE = 0.9f
private const val LEAST_WIDTH = 380
private const val LEAST_HEIGHT = 520

/** Often enough to be on time, and to see soon that a presentation is over. */
private const val TICK_MILLIS = 10_000L
private const val MINUTE_MILLIS = 60_000L

@Suppress("InjectDispatcher") // The one place that chooses it.
fun runDesktop(folder: DataFolder, instance: SingleInstance, inTray: Boolean) {
    val icon = BitmapPainter(
        ImageIO.read(DesktopState::class.java.getResourceAsStream("/tawa/tawa.png")).toComposeImageBitmap(),
    )
    // On Linux Java names the windows after the class at the bottom of this call. tawa.desktop has that name, by which
    // the desktop finds the icon. The picture above comes first: with it Skiko sets the scale of the screen.
    if (isLinux) Toolkit.getDefaultToolkit()
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    val parts = DesktopParts(folder, scope)
    val graph = AppGraph(parts, scope)
    val reminders = DesktopReminders(graph, parts)
    parts.autostart.refresh()
    // Before the first window is drawn.
    if (isLinux) LinuxTheme.refresh()
    val state = DesktopState(reminders, scope, inTray)
    // Not after quit(), which leaves nothing running to keep.
    Runtime.getRuntime().addShutdownHook(Thread { graph.keepSitting() })
    // Not on the thread of the windows: quit() blocks that one while the sync sends what waits.
    val syncing = scope.launch(Dispatchers.Default) { graph.sync.run() }
    application {
        val quit: () -> Unit = {
            runBlocking(Dispatchers.Default) { graph.close(syncing) }
            exitApplication()
        }
        // Made from the real quit: state.quit is empty where the tray offers the quit instead.
        val farewell = remember { desktopFarewell(folder, parts.autostart, quit) }
        LaunchedEffect(Unit) {
            instance.listen { request ->
                EventQueue.invokeLater {
                    when (request) {
                        Request.SHOW -> state.openWindow()
                        Request.STAY -> Unit
                        Request.QUIT -> quit()
                    }
                }
            }
        }
        LaunchedEffect(Unit) { graph.followSittings() }
        LaunchedEffect(Unit) {
            // Apart from the reminders, which must not wait for a download.
            while (true) {
                graph.update(isHidden = { !state.isWindowOpen })
                delay(TICK_MILLIS.milliseconds)
            }
        }
        val presenting = watchReminders(graph, reminders, parts.settings)

        val choices by parts.settings.choices.collectAsState()
        val texts = parts.texts.of(choices.language)
        // For the date and time fields of the libraries.
        remember(texts) { Locale.setDefault(texts.locale.toJava()) }
        CompositionLocalProvider(LocalTexts provides texts) {
            val hasTray = rememberHasTray()
            SideEffect { state.quit = quit.takeUnless { hasTray } }
            if (hasTray) {
                val actions = TrayMenuActions(state::openWindow, parts.settings::setPaused, quit)
                TawaTray(icon, choices.paused, choices.textSize, actions) { content ->
                    DesktopTheme(choices.theme, choices.textSize, content)
                }
            }
            if (state.hasWindow) MainWindow(graph, parts, state, icon, choices, farewell)
            Reminding(reminders, state, choices, presenting)
        }
    }
}

/** The pop-up of the reminders that wait, unless something is shown full screen. */
@Suppress("InjectDispatcher") // As in runDesktop.
@Composable
private fun Reminding(reminders: DesktopReminders, state: DesktopState, choices: DesktopChoices, presenting: Boolean) {
    val notices by reminders.notices.shown.collectAsState()
    if (isLinux) {
        LaunchedEffect(state.frontSignal, notices.isEmpty()) {
            withContext(Dispatchers.IO) { LinuxTheme.refresh() }
        }
    }
    if (notices.isNotEmpty() && !presenting) {
        ReminderPopup(notices, choices.textSize, state.actions) { content ->
            DesktopTheme(choices.theme, choices.textSize, content)
        }
    }
    // In the same corner, so it waits until no reminder is there.
    val missed by reminders.comeBack.shown.collectAsState()
    if (missed && notices.isEmpty() && !presenting) {
        val open = {
            reminders.comeBack.dismiss()
            state.openWindow()
        }
        ComeBackPopup(choices.textSize, onOpen = open, onClose = reminders.comeBack::dismiss) { content ->
            DesktopTheme(choices.theme, choices.textSize, content)
        }
    }
}

/** Runs the reminders for as long as the app runs; `true` while something is shown full screen. */
@Suppress("InjectDispatcher")
@Composable
private fun watchReminders(graph: AppGraph, reminders: DesktopReminders, settings: DesktopSettings): Boolean {
    var presenting by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val time = SystemTimeProvider()
        while (true) {
            presenting = withContext(Dispatchers.Default) { isPresenting() }
            graph.tick()
            reminders.tick(settings.choices.value.paused, presenting)
            // The reminders are set to whole minutes, so one of the looks falls just after each.
            val toNextMinute = MINUTE_MILLIS - time.now().toEpochMilliseconds() % MINUTE_MILLIS
            delay(minOf(TICK_MILLIS, toNextMinute + 1).milliseconds)
        }
    }
    return presenting
}

/** Some Linux desktops have no place for tray icons, and at login that place may come later than the app. */
@Composable
private fun rememberHasTray(): Boolean {
    var hasTray by remember { mutableStateOf(isTraySupported) }
    LaunchedEffect(Unit) {
        while (!hasTray) {
            delay(TICK_MILLIS.milliseconds)
            hasTray = isTraySupported
        }
    }
    return hasTray
}

@Composable
private fun TawaTray(
    icon: Painter,
    paused: Boolean,
    textSize: Int,
    actions: TrayMenuActions,
    theme: @Composable (@Composable () -> Unit) -> Unit,
) {
    val tooltip = if (paused) ownTexts().pausedTooltip else "Tawa"
    MenuTray(icon, tooltip, paused, textSize, actions, theme)
}

@Composable
private fun MainWindow(
    graph: AppGraph,
    parts: DesktopParts,
    state: DesktopState,
    icon: Painter,
    choices: DesktopChoices,
    farewell: Farewell,
) {
    val free = remember { GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds }
    val windowState = rememberWindowState(
        placement = WindowPlacement.Maximized,
        size = DpSize(
            minOf(WIDTH.toFloat(), free.width * FREE_SHARE).dp,
            minOf(HEIGHT.toFloat(), free.height * FREE_SHARE).dp,
        ),
        position = WindowPosition(Alignment.Center),
    )
    val handlers = remember { BackHandlers() }
    Window(
        onCloseRequest = state::closeWindow,
        state = windowState,
        visible = state.isWindowOpen,
        title = "Tawa",
        icon = icon,
        onKeyEvent = { it.type == KeyEventType.KeyDown && it.key == Key.Escape && handlers.back() },
    ) {
        LaunchedEffect(Unit) { window.minimumSize = Dimension(LEAST_WIDTH, LEAST_HEIGHT) }
        LaunchedEffect(state.frontSignal) {
            window.extendedState = window.extendedState and Frame.ICONIFIED.inv()
            window.toFront()
            window.requestFocus()
        }
        DesktopTheme(choices.theme, choices.textSize) {
            WindowContent(graph, parts, state, handlers, farewell = farewell)
        }
    }
}

/**
 * What is in the main window: the app, and the question of a mantra reminder over it. [farewell]: the page of the last
 * native version over the app, `null` where there is none; only the main window has one.
 */
@Composable
fun WindowContent(
    graph: AppGraph,
    parts: DesktopParts,
    state: DesktopState,
    handlers: BackHandlers,
    owner: ViewModelStoreOwner = rememberAppViewModels(),
    farewell: Farewell? = null,
) {
    AppFrame(
        graph = graph,
        handlers = handlers,
        owner = owner,
        links = if (isLinux) XdgUriHandler else LocalUriHandler.current,
        settings = AppSettings(
            screen = { WindowsSettingsScreen(parts.settings, parts.autostart, state.quit) },
            signal = gongSettings(),
            reminders = reminderControls(parts.settings),
            farewell = farewell,
        ),
        openTimerSignal = state.timerSignal,
        overlay = {
            state.asking?.let { notice ->
                MalaCountDialog(
                    practiceName = notice.practiceName,
                    initial = null,
                    onConfirm = { malas -> state.recordMalas(notice, malas) },
                    onDismiss = state::stopAsking,
                )
            }
        },
    )
}

/** The chosen theme; on Linux the system's dark setting is asked of the desktop, which Java does not know. */
@Composable
private fun DesktopTheme(theme: ThemeChoice, textSize: Int, content: @Composable () -> Unit) = ChosenTheme(
    theme = theme,
    systemDark = isSystemInDarkTheme() || LinuxTheme.isDark,
    content = { ScaledText(textSize, content) },
)
