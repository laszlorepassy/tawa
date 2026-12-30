@file:OptIn(ExperimentalWasmJsInterop::class)
@file:Suppress("UnusedParameter", "TooManyFunctions") // detekt does not see parameters used in js() bodies.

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

    /** The id of that history entry, while [hasHistory]: the state the entry was pushed with. */
    var historyId = 0

    /**
     * Counts the presses of the browser's Back that went to this entry; read by composition, so a screen still there is
     * listed again.
     */
    val pops = mutableIntStateOf(0)
}

/** The listed handlers, the last one composed is the last here. */
private val entries = mutableListOf<BackEntry>()

/**
 * The history entries that our own `history.back()` or `history.go()` makes: their `popstate` is not a press of Back.
 */
private var ignoredPops = 0

/**
 * The entries whose push waits for our own `history.back()` on its way. A `pushState` made in between lands on the
 * entry that is going away, so a screen closed and another opened at once left the history one step off, and the next
 * close went one step too far (to about:blank). So the history is changed one step at a time.
 */
private val waitingPushes = mutableListOf<BackEntry>()

/**
 * The ids of the history entries of this page, oldest first; each entry's state holds its id, and ids only grow, so
 * the order of the ids is the order of the entries. [historyPos] is the one shown. It follows every `popstate`, so it
 * matches the browser's own history, forward entries included.
 */
private val historyIds = mutableListOf<Int>()
private var historyPos = 0

/** The last id given out. */
private var lastHistoryId = 0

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
        goHistoryBy(-1)
    }
}

/** Pushes the entry now, or once the back on its way has come (see [waitingPushes]). */
private fun BackEntry.pushWhenIdle() {
    if (ignoredPops > 0) waitingPushes += this else pushNow()
}

/**
 * A new history entry, with a new id. The browser drops the entries ahead of the one shown, and so does the mirror
 * [historyIds]: the history never keeps a forward entry of a screen that was closed.
 */
private fun BackEntry.pushNow() {
    if (!isListed || hasHistory) return
    lastHistoryId++
    while (historyIds.size > historyPos + 1) historyIds.removeAt(historyIds.lastIndex)
    historyIds += lastHistoryId
    historyPos = historyIds.lastIndex
    pushHistoryEntry(lastHistoryId)
    historyId = lastHistoryId
    hasHistory = true
}

private fun flushWaitingPushes() {
    if (ignoredPops > 0) return
    val waiting = waitingPushes.toList()
    waitingPushes.clear()
    waiting.forEach { it.pushNow() }
}

/**
 * The browser moved to the entry with [id]. Back closes the screens whose entries were passed, the one composed last
 * first. Forward goes to an entry whose screen was closed by a Back: that screen cannot be opened again from here (its
 * handler has no way to reopen it), so the page shows no screen for it. It does not step back either: a step back
 * from the entry the app opened on would leave the app for the address before it.
 */
private fun onPopState(id: Int) {
    val oldPos = historyPos
    var newPos = historyIds.indexOf(id)
    if (newPos < 0) {
        // Not an entry of this page's history (the page was reloaded, say): the history starts over at this entry.
        historyIds.clear()
        historyIds += id
        newPos = 0
    }
    historyPos = newPos
    if (ignoredPops > 0) {
        ignoredPops--
        flushWaitingPushes()
        return
    }
    if (newPos > oldPos) return
    // The browser has already taken its entries; the screens above the entry it went to are closed, the last first.
    var top = entries.lastOrNull()
    while (top != null && top.historyId > id) {
        entries.removeAt(entries.lastIndex)
        top.isListed = false
        top.hasHistory = false
        top.pops.intValue++
        top.onBack()
        top = entries.lastOrNull()
    }
}

private fun listen() {
    if (listening) return
    listening = true
    historyIds.clear()
    historyIds += currentHistoryId()
    historyPos = 0
    lastHistoryId = historyIds[0]
    installPopCounter()
    installEscapeCounter()
    // Each press is taken in turn; the counter keeps the presses that come while the loop is busy.
    popScope.launch {
        while (true) {
            onPopState(historyIdOf(nextPopPress().await<JsAny?>()))
        }
    }
    // Escape closes the screen on top. A window listener, not a key handler of the page: the keys go where the focus
    // is, and after a tap on a button that is not the page's root.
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

/** A new entry with the address of the page, whose state is the [id] of the entry, so that the Back takes it first. */
private fun pushHistoryEntry(id: Int): Unit = js("history.pushState({ tawaId: id }, '')")

/** The id in the state of the entry the browser shows; `0` for the page's first entry, which has no state. */
private fun currentHistoryId(): Int =
    js("(history.state && typeof history.state.tawaId === 'number') ? history.state.tawaId : 0")

/** The id that a `popstate` carried, as the loop took it from the page's counter. */
private fun historyIdOf(id: JsAny?): Int = js("(id ?? 0)")

/** Moves the browser through its history by [steps]: negative is back. */
private fun goHistoryBy(steps: Int): Unit = js("history.go(steps)")

/**
 * One listener for the page: it counts the presses of Back, and keeps the id of each in order; it wakes the waiting
 * loop.
 */
private fun installPopCounter(): Unit = js(
    """(() => {
        if (window.tawaPops) return;
        const counter = window.tawaPops = { ids: [], wake: null };
        window.addEventListener('popstate', (e) => {
            counter.ids.push(e.state && typeof e.state.tawaId === 'number' ? e.state.tawaId : 0);
            if (counter.wake) { const wake = counter.wake; counter.wake = null; wake(); }
        });
    })()""",
)

/** Resolves with the id of the next press of Back, at once if one was counted and not taken yet. */
private fun nextPopPress(): Promise<JsAny?> = js(
    """new Promise((resolve) => {
        const counter = window.tawaPops;
        if (counter.ids.length > 0) { resolve(counter.ids.shift()); return; }
        counter.wake = () => resolve(counter.ids.shift());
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
