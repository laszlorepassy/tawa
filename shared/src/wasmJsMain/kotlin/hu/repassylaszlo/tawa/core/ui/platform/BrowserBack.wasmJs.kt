@file:OptIn(ExperimentalWasmJsInterop::class)

package hu.repassylaszlo.tawa.core.ui.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.JsAny
import kotlin.js.Promise
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.await
import kotlinx.coroutines.launch

/**
 * One enabled [BackHandler]. While it is listed it has an entry in the browser's history, so the browser's Back (the
 * button, the mouse's back key, the swipe on a phone) closes the screen that was composed last, and does not leave the
 * page while some screen can take it.
 */
private class BackEntry(val onBack: () -> Unit) {
    /** Whether the entry is in [entries], the handlers on screen. */
    var isListed = false

    /** Whether the history still has the entry of this handler. */
    var hasHistory = false

    /** Counts the presses of the browser's Back that went to this entry; read by composition, so a screen still there is listed again. */
    val pops = mutableIntStateOf(0)
}

/** The listed handlers, the last one composed is the last here. */
private val entries = mutableListOf<BackEntry>()

/** The history entries that our own `history.back()` removes: their `popstate` is not a press of Back. */
private var ignoredPops = 0

/**
 * The entries whose push waits for our own `history.back()` on its way. A `pushState` made in between lands on the entry
 * that is going away, so a screen closed and another opened at once left the history one step off, and the next close
 * went one step too far (to about:blank). So the history is changed one step at a time.
 */
private val waitingPushes = mutableListOf<BackEntry>()

private var listening = false

/** Keeps the loop that takes the browser's Back presses, from the page's counter of them. */
private val popScope: CoroutineScope by lazy { MainScope() }

/**
 * The browser's Back. Before this, the web app left the page at once, and the screens could not take it. Now a screen
 * that closes itself removes its history entry again, so the history stays in step with the screens that are open.
 */
@Composable
actual fun BackHandler(enabled: Boolean, onBack: () -> Unit) {
    val latest by rememberUpdatedState(onBack)
    val entry = remember { BackEntry { latest() } }
    val pops = entry.pops.intValue
    DisposableEffect(enabled) {
        if (enabled) entry.list()
        onDispose { entry.unlist() }
    }
    // The browser's Back took the entry, and the screen stayed: it is listed again, with a new history entry.
    LaunchedEffect(pops) {
        if (pops > 0 && enabled) entry.list()
    }
}

private fun BackEntry.list() {
    if (isListed) return
    isListed = true
    entries += this
    listen()
    pushWhenIdle()
}

/** Closing a screen pops exactly its own entry: one `history.back()`, whose `popstate` is then ignored. */
private fun BackEntry.unlist() {
    if (!isListed) return
    isListed = false
    entries -= this
    if (hasHistory) {
        hasHistory = false
        ignoredPops++
        goBackInHistory()
    }
}

/** Pushes the entry now, or once the back on its way has come (see [waitingPushes]). */
private fun BackEntry.pushWhenIdle() {
    if (ignoredPops > 0) waitingPushes += this else pushNow()
}

private fun BackEntry.pushNow() {
    if (!isListed || hasHistory) return
    pushHistoryEntry()
    hasHistory = true
}

private fun flushWaitingPushes() {
    if (ignoredPops > 0) return
    val waiting = waitingPushes.toList()
    waitingPushes.clear()
    waiting.forEach { it.pushNow() }
}

private fun onPopState() {
    if (ignoredPops > 0) {
        ignoredPops--
        flushWaitingPushes()
        return
    }
    // The browser has already taken its entry; the handler composed last is the one that is closed.
    val top = entries.lastOrNull() ?: return
    entries.removeAt(entries.lastIndex)
    top.isListed = false
    top.hasHistory = false
    top.pops.intValue++
    top.onBack()
}

private fun listen() {
    if (listening) return
    listening = true
    installPopCounter()
    installEscapeCounter()
    // Each press is taken in turn; the counter keeps the presses that come while the loop is busy.
    popScope.launch {
        while (true) {
            nextPopPress().await<JsAny?>()
            onPopState()
        }
    }
    // Escape closes the screen on top. A window listener, not a key handler of the page: the keys go where the focus is,
    // and after a tap on a button that is not the page's root.
    popScope.launch {
        while (true) {
            nextEscapePress().await<JsAny?>()
            closeTopBrowserScreen()
        }
    }
}

/** One listener for the window: it counts the presses of Escape, and wakes the waiting loop. */
private fun installEscapeCounter(): Unit = js(
    """(() => {
        if (window.tawaEscapes) return;
        const counter = window.tawaEscapes = { pending: 0, wake: null };
        window.addEventListener('keydown', (e) => {
            if (e.key !== 'Escape' || e.repeat) return;
            counter.pending++;
            if (counter.wake) { const wake = counter.wake; counter.wake = null; wake(); }
        });
    })()""",
)

/** Resolves at the next press of Escape, at once if one was counted and not taken yet. */
private fun nextEscapePress(): Promise<JsAny?> = js(
    """new Promise((resolve) => {
        const counter = window.tawaEscapes;
        if (counter.pending > 0) { counter.pending--; resolve(null); return; }
        counter.wake = () => { counter.pending--; resolve(null); };
    })""",
)

/** A new entry with the same address, so that the Back takes it first. */
private fun pushHistoryEntry(): Unit = js("history.pushState(null, '')")

private fun goBackInHistory(): Unit = js("history.back()")

/** One listener for the page: it counts the presses of Back, and wakes the waiting loop. */
private fun installPopCounter(): Unit = js(
    """(() => {
        if (window.tawaPops) return;
        const counter = window.tawaPops = { pending: 0, wake: null };
        window.addEventListener('popstate', () => {
            counter.pending++;
            if (counter.wake) { const wake = counter.wake; counter.wake = null; wake(); }
        });
    })()""",
)

/** Resolves at the next press of Back, at once if one was counted and not taken yet. */
private fun nextPopPress(): Promise<JsAny?> = js(
    """new Promise((resolve) => {
        const counter = window.tawaPops;
        if (counter.pending > 0) { counter.pending--; resolve(null); return; }
        counter.wake = () => { counter.pending--; resolve(null); };
    })""",
)

/**
 * Closes the screen that was composed last, as the browser's Back does; `false` when no screen takes it. Escape uses it
 * too: the browser's screens take Back through their history entries, not through [BackHandlers], so Escape has to ask
 * them here.
 */
fun closeTopBrowserScreen(): Boolean {
    val top = entries.lastOrNull() ?: return false
    top.onBack()
    return true
}
