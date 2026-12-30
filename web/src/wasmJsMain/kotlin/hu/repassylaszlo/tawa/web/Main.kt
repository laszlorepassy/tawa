@file:OptIn(ExperimentalWasmJsInterop::class, ExperimentalComposeUiApi::class)

package hu.repassylaszlo.tawa.web

import androidx.compose.foundation.layout.Box
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.produceState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import hu.repassylaszlo.tawa.core.ui.ScaledText
import hu.repassylaszlo.tawa.core.ui.platform.BackHandler
import hu.repassylaszlo.tawa.portability.BackupRoute
import hu.repassylaszlo.tawa.portability.LocalWeeklyBackupRow
import hu.repassylaszlo.tawa.portability.WeeklyBackupDownload
import hu.repassylaszlo.tawa.core.ui.platform.BackHandlers
import hu.repassylaszlo.tawa.core.ui.text.LocalTexts
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.theme.ChosenTheme
import hu.repassylaszlo.tawa.scheduling.upcomingReminders
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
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
            ComposeViewport(VIEWPORT) {
                OtherTabNotice()
                LaunchedEffect(Unit) { hideSplash() }
            }
            return@launch
        }
        listenForRaise()
        val scope = MainScope()
        val dataStore = browserPreferences()
        val settings = WebSettings(dataStore, scope, first = dataStore.data.first())
        val texts = WebTexts(settings)
        val database = AppDatabase.open(databaseWorker())
        val parts = WebParts(database, dataStore, texts, settings, scope)
        // Before the app reads the disk: a sitting whose page went away is recorded to its last sign, not to its length.
        recoverAbandonedSitting(nowMillis().toLong())
        signSittingOnHide()
        val graph = AppGraph(parts, scope, pause = { sleepInBackground(it) })
        val reminders = WebReminders(graph, parts)
        val weekly = WeeklyBackupDownload(graph.exporter, graph.timeProvider)
        syncWhileVisible(graph.sync, scope)
        runReminders(graph, reminders, weekly, settings, scope)
        notifyReminders(reminders, texts, scope)
        val records = database.invalidationTracker.createFlow("practices", "entries")
            .map { graph.exporter.buildBackup().practices.isNotEmpty() }
        askForNotificationsAtFirstPractice(records, scope)
        ComposeViewport(VIEWPORT) {
            val hasRecords by produceState(false) { value = records.first { it } }
            WebApp(graph, settings, texts, reminders, weekly, hasRecords)
            LaunchedEffect(Unit) { hideSplash() }
        }
    }
}

/**
 * Asks for the notifications when the first practice is added: the click that saved it is recent enough for the browser.
 * Where it is not, the notice over the app still offers them.
 */
private fun askForNotificationsAtFirstPractice(records: Flow<Boolean>, scope: CoroutineScope) {
    scope.launch {
        var had: Boolean? = null
        records.collect { has ->
            if (had == false && has) BrowserNotifications.ask()
            had = has
        }
    }
}

/** Takes away the "loading" of index.html, which is over the page until the app is drawn. */
private fun hideSplash(): Unit = js("document.getElementById('loading')?.remove()")

/** A reminder that comes up is notified too, once. */
private fun notifyReminders(reminders: WebReminders, texts: WebTexts, scope: CoroutineScope) {
    scope.launch {
        var seen = emptySet<Long>()
        reminders.notices.shown.collect { shown ->
            shown.filter { it.occurrenceId !in seen }.forEach {
                val body = texts.current().get(Str.web_notification_reminder)
                showNotification(it.practiceName, body, "tawa-reminder-${it.occurrenceId}")
            }
            seen = shown.map { it.occurrenceId }.toSet()
        }
    }
}

/** As often as the desktop checks its reminders: often enough to be on time. */
private const val REMINDER_TICK_MILLIS = 10_000L

/**
 * Runs the reminders for as long as the page is open, and the periodic work of the app with them. The periodic work
 * (among it the weekly backup download) runs only while the page is in front; the reminders run in the background too.
 */
private fun runReminders(
    graph: AppGraph,
    reminders: WebReminders,
    weekly: WeeklyBackupDownload,
    settings: WebSettings,
    scope: CoroutineScope,
) {
    scope.launch {
        var nextBackupCheck = 0.0
        while (true) {
            // One failed round, for one with a full storage, must not be the last one.
            try {
                if (isPageInFront()) {
                    graph.tick()
                    // At the start, and then every so often: a week's backup is due once in a week, the check is cheap.
                    if (nowMillis() >= nextBackupCheck) {
                        nextBackupCheck = nowMillis() + BACKUP_CHECK_MILLIS
                        weekly.checkDue()
                    }
                }
                reminders.tick(paused = settings.choices.value.paused)
                if (WebPush.isOn) updatePush(graph, settings.choices.value.paused)
                // Also in the background: the worker's timer keeps it going, so a running sitting's last sign stays recent.
                signSittingAlive(nowMillis().toLong())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                println("Reminders: $e")
            }
            sleepInBackground(REMINDER_TICK_MILLIS)
        }
    }
}

/** What the closed app's notifications are to say and when, as site/sw.js reads it. Paused, there is none. */
private suspend fun updatePush(graph: AppGraph, paused: Boolean) {
    val coming = if (paused) emptyList() else upcomingReminders(graph.daos, graph.timeProvider, PUSH_DAYS)
    val plan = buildJsonObject {
        put("body", graph.texts.current().get(Str.web_notification_reminder))
        putJsonArray("reminders") {
            coming.forEach {
                addJsonObject {
                    put("at", it.at.toEpochMilliseconds())
                    put("name", it.practiceName)
                }
            }
        }
    }.toString()
    WebPush.update(plan, coming.map { it.at })
}

/** How often an open page checks whether the weekly backup is due. */
private const val BACKUP_CHECK_MILLIS = 10 * 60 * 1000.0

private fun nowMillis(): Double = js("Date.now()")

/** Whether the page is the one the user looks at; a hidden tab is not. */
private fun isPageInFront(): Boolean = js("document.visibilityState === 'visible'")

/** The database runs in its own worker, so that its file is written off the page's thread. */
private fun databaseWorker(): Worker =
    js("""new Worker(new URL("tawa-worker/worker.js", import.meta.url), { type: "module" })""")

@Composable
private fun OtherTabNotice() {
    Surface(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(browserTexts().get(Str.web_other_tab))
        }
    }
}

/** For the texts site/index.html writes itself, such as the offer of a new version. */
private fun tellPageLanguage(tag: String?): Unit = js("void (window.tawaSetLanguage && window.tawaSetLanguage(tag))")

/** The app in the page: its language and theme, then the shared frame. */
@Composable
private fun WebApp(
    graph: AppGraph,
    settings: WebSettings,
    texts: WebTexts,
    reminders: WebReminders,
    weekly: WeeklyBackupDownload,
    hasRecords: Boolean,
) {
    val choices by settings.choices.collectAsState()
    // The backup screen opens over the app, from the settings and from the reminder; it is not a route of the app.
    var backupOpen by remember { mutableStateOf(false) }
    // Counts the sittings begun from a reminder: each opens the timer, as on the desktop.
    val timerSignal = remember { mutableIntStateOf(0) }
    // The answers of the reminders run here, not in the question's dialog, which leaves the composition on its answer.
    val answers = rememberCoroutineScope()
    // The screens of the app use the BackHandler of the browser (see BrowserBack): Escape closes the screen on top there.
    val handlers = remember { BackHandlers() }
    LaunchedEffect(choices.language) { tellPageLanguage(choices.language.tag) }
    CompositionLocalProvider(
        LocalTexts provides texts.of(choices.language),
        // The browser keeps no backup folder: the backups are downloads.
        LocalWeeklyBackupRow provides { WeeklyDownloadRow() },
    ) {
        ChosenTheme(theme = choices.theme) {
            ScaledText(choices.textSize) {
                Box(Modifier.fillMaxSize()) {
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
                        openTimerSignal = timerSignal.intValue,
                        overlay = {
                            WebNotices(backupOpen, hasRecords, weekly, reminders.comeBack) { backupOpen = true }
                            if (backupOpen) BackupOverlay(onClose = { backupOpen = false })
                            WebReminderQuestion(reminders, answers) { timerSignal.intValue++ }
                        },
                    )
                }
            }
        }
    }
}

/** The shared backup screen, over the app. Its arrow and the browser's Back close it. */
@Composable
private fun BackupOverlay(onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    CompositionLocalProvider(LocalBackToMore provides onClose) {
        Surface(Modifier.fillMaxSize()) { BackupRoute() }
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
