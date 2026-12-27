@file:OptIn(ExperimentalWasmJsInterop::class)

package hu.repassylaszlo.tawa.web

import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.JsBoolean
import kotlin.js.Promise
import kotlin.js.toBoolean
import kotlinx.coroutines.await

/**
 * Whether this page may use the data. Only one page may hold the SQLite file (the `opfs-sahpool` storage allows one),
 * so the first page holds the Web Lock `tawa-data` until it is closed; any other page gets `false` and shows a notice.
 * Without Web Locks (a page that is not secure) the page is let in, as the data cannot be shared then either.
 */
suspend fun acquireDataLock(): Boolean = lockRequest().await<JsBoolean>().toBoolean()

// The callback returns a promise that never settles while the lock is held, so the browser keeps it.
private fun lockRequest(): Promise<JsBoolean> = js(
    """navigator.locks
        ? new Promise((resolve) => navigator.locks.request('tawa-data', { ifAvailable: true }, (lock) => {
            resolve(lock !== null);
            return lock ? new Promise(() => {}) : undefined;
          }))
        : Promise.resolve(true)""",
)
