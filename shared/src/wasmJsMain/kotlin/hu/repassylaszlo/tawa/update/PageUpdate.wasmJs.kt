@file:OptIn(ExperimentalWasmJsInterop::class)

package hu.repassylaszlo.tawa.update

import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.Promise
import kotlinx.coroutines.await

actual fun pageUpdate(): PageUpdate? = object : PageUpdate {
    override suspend fun look(): UpdateFound = when (lookForVersion().await<JsString>().toString()) {
        "latest" -> UpdateFound.LATEST
        "newer" -> UpdateFound.NEWER
        else -> UpdateFound.FAILED
    }

    override fun apply() = activateWaiting()
}

/** Asks the server for the service worker again, and waits until a new one has all its files. */
private fun lookForVersion(): Promise<JsString> = js(
    """(async () => {
        try {
            const registration = await navigator.serviceWorker.getRegistration();
            if (!registration) return 'failed';
            await registration.update();
            const worker = registration.installing;
            if (worker) {
                await new Promise((resolve) => {
                    const seen = () => { if (worker.state !== 'installing') resolve(); };
                    worker.addEventListener('statechange', seen);
                    seen();
                });
                if (worker.state === 'redundant') return 'failed';
            }
            return registration.waiting ? 'newer' : 'latest';
        } catch (error) {
            return 'failed';
        }
    })()""",
)

/** The page's script loads it again when the new service worker has taken over. */
private fun activateWaiting(): Unit = js(
    """{ navigator.serviceWorker.getRegistration().then((r) => r && r.waiting && r.waiting.postMessage('activate')); }""",
)
