@file:OptIn(ExperimentalWasmJsInterop::class, ExperimentalComposeUiApi::class)

package hu.repassylaszlo.tawa.web

import androidx.compose.foundation.layout.Box
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.ComposeViewport
import androidx.datastore.preferences.core.Preferences
import hu.repassylaszlo.tawa.core.data.AppDatabase
import hu.repassylaszlo.tawa.core.data.open
import hu.repassylaszlo.tawa.core.di.AppGraph
import hu.repassylaszlo.tawa.core.ui.AppFrame
import hu.repassylaszlo.tawa.core.ui.AppSettings
import hu.repassylaszlo.tawa.core.ui.LocalBackToMore
import hu.repassylaszlo.tawa.core.ui.platform.BackHandler
import hu.repassylaszlo.tawa.core.ui.platform.browserCanPickFolder
import hu.repassylaszlo.tawa.core.ui.platform.closeTopBrowserScreen
import hu.repassylaszlo.tawa.portability.BackupRoute
import hu.repassylaszlo.tawa.core.ui.platform.BackHandlers
import hu.repassylaszlo.tawa.core.ui.text.LocalTexts
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.theme.ChosenTheme
import kotlin.js.ExperimentalWasmJsInterop
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.w3c.dom.Worker

/** The element of index.html that the app is drawn in. */
private const val VIEWPORT = "app"

/**
 * Starts the app in the browser. A page that cannot have the data, because another tab has it, only says so. The
 * settings are read before the first frame, so that the page does not change its look at once.
 */
fun main() {
    MainScope().launch {
        if (!acquireDataLock()) {
            askOtherTabToRaise()
            ComposeViewport(VIEWPORT) { OtherTabNotice() }
            return@launch
        }
        listenForRaise()
        askForPersistentStorage()
        val scope = MainScope()
        val dataStore = browserPreferences()
        val settings = WebSettings(dataStore, scope, first = dataStore.data.first())
        val texts = WebTexts(settings)
        val database = AppDatabase.open(databaseWorker())
        val parts = WebParts(database, dataStore, texts, settings, scope)
        val graph = AppGraph(parts, scope, pause = { sleepInBackground(it) })
        val reminders = WebReminders(graph, parts)
        syncWhileVisible(graph.sync, scope)
        runReminders(graph, reminders, settings, scope)
        ComposeViewport(VIEWPORT) { WebApp(graph, settings, texts, reminders) }
    }
}

/** As often as the desktop checks its reminders: often enough to be on time. */
private const val REMINDER_TICK_MILLIS = 10_000L

/**
 * Runs the reminders for as long as the page is open, and the periodic work of the app with them. The periodic work
 * (among it the weekly backup to a folder) runs only while the page is in front; the reminders run in the background too.
 */
private fun runReminders(graph: AppGraph, reminders: WebReminders, settings: WebSettings, scope: CoroutineScope) {
    scope.launch {
        while (true) {
            if (isPageInFront()) graph.tick()
            reminders.tick(paused = settings.choices.value.paused)
            sleepInBackground(REMINDER_TICK_MILLIS)
        }
    }
}

/** Whether the page is the one the user looks at; a hidden tab is not. */
private fun isPageInFront(): Boolean = js("document.visibilityState === 'visible'")

/** The database runs in its own worker, so that its file is written off the page's thread. */
private fun databaseWorker(): Worker =
    js("""new Worker(new URL("tawa-worker/worker.js", import.meta.url), { type: "module" })""")

/**
 * Asks the browser to keep the data when it runs short of space. Not waited for: the browser decides, and the answer is
 * only a yes or a no.
 */
private fun askForPersistentStorage(): Unit =
    js("void (navigator.storage && navigator.storage.persist && navigator.storage.persist())")

@Composable
private fun OtherTabNotice() {
    Surface(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(browserTexts().get(Str.web_other_tab))
        }
    }
}

/** The app in the page: its language and theme, then the shared frame. */
@Composable
private fun WebApp(graph: AppGraph, settings: WebSettings, texts: WebTexts, reminders: WebReminders) {
    val choices by settings.choices.collectAsState()
    // The backup screen opens over the app, from the settings and from the reminder; it is not a route of the app.
    var backupOpen by remember { mutableStateOf(false) }
    val handlers = remember { BackHandlers() }
    val focus = remember { FocusRequester() }
    // Escape closes the screen on top, as on the desktop. Key presses reach the page only while it has the focus.
    LaunchedEffect(Unit) { focus.requestFocus() }
    CompositionLocalProvider(LocalTexts provides texts.of(choices.language)) {
        ChosenTheme(theme = choices.theme) {
            Box(
                Modifier
                    .fillMaxSize()
                    .focusRequester(focus)
                    .focusable()
                    .onKeyEvent { it.type == KeyEventType.KeyDown && it.key == Key.Escape && (handlers.back() || closeTopBrowserScreen()) },
            ) {
                AppFrame(
                    graph = graph,
                    handlers = handlers,
                    links = LocalUriHandler.current,
                    settings = AppSettings(
                        // Only the notification status is here; the other settings come with the settings screen (see web-terv.md).
                        screen = { WebSettingsScreen(settings, onBackup = { backupOpen = true }) },
                        signal = webSignal(),
                        reminders = webReminderControls(settings),
                    ),
                    openTimerSignal = 0,
                    overlay = {
                        WebNotices(backupOpen, onBackup = { backupOpen = true })
                        if (backupOpen) BackupOverlay(onClose = { backupOpen = false })
                        WebReminderQuestion(reminders)
                    },
                )
            }
        }
    }
}

/** The shared backup screen, over the app. Its arrow and the browser's Back close it. */
@Composable
private fun BackupOverlay(onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    CompositionLocalProvider(LocalBackToMore provides onClose) {
        // The weekly backup to a folder needs the browser's folder picker (Chrome and Edge); elsewhere the row stays hidden.
        Surface(Modifier.fillMaxSize()) { BackupRoute(showsAutoBackup = remember { browserCanPickFolder() }) }
    }
}

/**
 * The second tab asks the first one, which holds the data, to come to the front. It is best-effort: a browser may keep
 * the front for itself, and then the first tab is only a tab to switch to.
 */
private fun askOtherTabToRaise(): Unit = js(
    """void (() => {
        const channel = new BroadcastChannel('tawa-raise');
        channel.postMessage('raise');
        setTimeout(() => channel.close(), 1000);
    })()""",
)

/** The first tab listens for that request, and asks the browser to show it (see [askOtherTabToRaise]). */
private fun listenForRaise(): Unit = js(
    """void (new BroadcastChannel('tawa-raise').onmessage = () => window.focus())""",
)
