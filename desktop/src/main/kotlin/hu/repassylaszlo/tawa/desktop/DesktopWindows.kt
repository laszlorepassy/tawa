package hu.repassylaszlo.tawa.desktop

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import hu.repassylaszlo.tawa.core.di.AppGraph
import hu.repassylaszlo.tawa.core.time.SystemTimeProvider
import hu.repassylaszlo.tawa.core.ui.AppSettings
import hu.repassylaszlo.tawa.core.ui.ThemeChoice
import hu.repassylaszlo.tawa.core.ui.TawaApp
import hu.repassylaszlo.tawa.core.ui.platform.BackHandlers
import hu.repassylaszlo.tawa.core.ui.platform.LocalBackHandlers
import hu.repassylaszlo.tawa.core.ui.platform.LocalMessageBar
import hu.repassylaszlo.tawa.core.ui.platform.LocalViewModelFactory
import hu.repassylaszlo.tawa.core.ui.platform.isLinux
import hu.repassylaszlo.tawa.core.ui.text.AppLocale
import hu.repassylaszlo.tawa.core.ui.text.LocalTexts
import hu.repassylaszlo.tawa.core.ui.text.toJava
import hu.repassylaszlo.tawa.core.ui.theme.TawaTheme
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
    application {
        val quit: () -> Unit = {
            runBlocking(Dispatchers.Default) { graph.close() }
            exitApplication()
        }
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
        LaunchedEffect(Unit) { graph.sync.run() }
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
                TawaTray(icon, choices.paused, actions) { content -> ChosenTheme(choices.theme, content) }
            }
            if (state.hasWindow) MainWindow(graph, parts, state, icon, choices.theme)
            val notices by reminders.notices.shown.collectAsState()
            if (isLinux) {
                LaunchedEffect(state.frontSignal, notices.isEmpty()) {
                    withContext(Dispatchers.IO) { LinuxTheme.refresh() }
                }
            }
            if (notices.isNotEmpty() && !presenting) {
                ReminderPopup(notices, state.actions) { content -> ChosenTheme(choices.theme, content) }
            }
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
    actions: TrayMenuActions,
    theme: @Composable (@Composable () -> Unit) -> Unit,
) {
    val tooltip = if (paused) ownTexts().pausedTooltip else "Tawa"
    MenuTray(icon, tooltip, paused, actions, theme)
}

/** The ViewModels live as long as the app: the window is only hidden, not closed. */
private class AppViewModels : ViewModelStoreOwner {
    override val viewModelStore = ViewModelStore()
}

@Composable
private fun MainWindow(graph: AppGraph, parts: DesktopParts, state: DesktopState, icon: Painter, theme: ThemeChoice) {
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
        ChosenTheme(theme) { WindowContent(graph, parts, state, handlers) }
    }
}

/** What is in the main window: the screens of Android, and the question of a mantra reminder over them. */
@Composable
fun WindowContent(graph: AppGraph, parts: DesktopParts, state: DesktopState, handlers: BackHandlers) {
    val owner = remember { AppViewModels() }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val links = if (isLinux) XdgUriHandler else LocalUriHandler.current
    CompositionLocalProvider(
        LocalUriHandler provides links,
        LocalViewModelStoreOwner provides owner,
        LocalViewModelFactory provides graph,
        LocalBackHandlers provides handlers,
        LocalMessageBar provides { text -> scope.launch { snackbar.showSnackbar(text) } },
    ) {
        Surface(Modifier.fillMaxSize()) {
            Box {
                TawaApp(
                    settings = AppSettings(
                        screen = { WindowsSettingsScreen(parts.settings, parts.autostart, state.quit) },
                        signal = gongSettings(),
                        reminders = reminderControls(parts.settings),
                    ),
                    openTimerSignal = state.timerSignal,
                )
                SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
            }
            state.asking?.let { notice ->
                MalaCountDialog(
                    practiceName = notice.practiceName,
                    initial = null,
                    onConfirm = { malas -> state.recordMalas(notice, malas) },
                    onDismiss = state::stopAsking,
                )
            }
        }
    }
}

@Composable
private fun ChosenTheme(theme: ThemeChoice, content: @Composable () -> Unit) = TawaTheme(
    darkTheme = when (theme) {
        ThemeChoice.SYSTEM -> isSystemInDarkTheme() || LinuxTheme.isDark
        ThemeChoice.LIGHT -> false
        ThemeChoice.DARK -> true
    },
    content = content,
)
