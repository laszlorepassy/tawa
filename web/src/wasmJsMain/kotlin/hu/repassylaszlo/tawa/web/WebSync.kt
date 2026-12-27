@file:OptIn(ExperimentalWasmJsInterop::class)

package hu.repassylaszlo.tawa.web

import hu.repassylaszlo.tawa.sync.Sync
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.JsAny
import kotlin.js.Promise
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.await

/**
 * Keeps the sync running while the page is in front, and only then: a hidden page closes its connection to the relay,
 * and connects again when it is shown. Nothing syncs in the background. A lost connection is tried again by the sync
 * itself, with a pause that grows.
 */
fun syncWhileVisible(sync: Sync, scope: CoroutineScope) {
    scope.launch {
        while (true) {
            pageShown().await<JsAny?>()
            coroutineScope {
                val running = launch { sync.run() }
                pageHidden().await<JsAny?>()
                // The run closes its connection and reports offline before this scope ends.
                running.cancel()
            }
        }
    }
}

/** Resolves when the page is in front, at once if it is. */
private fun pageShown(): Promise<JsAny?> = pageVisibility(wanted = "visible")

/** Resolves when the page is hidden, at once if it is. */
private fun pageHidden(): Promise<JsAny?> = pageVisibility(wanted = "hidden")

private fun pageVisibility(wanted: String): Promise<JsAny?> = js(
    """new Promise((resolve) => {
        if (document.visibilityState === wanted) { resolve(null); return; }
        const listen = () => {
            if (document.visibilityState !== wanted) return;
            document.removeEventListener('visibilitychange', listen);
            resolve(null);
        };
        document.addEventListener('visibilitychange', listen);
    })""",
)
