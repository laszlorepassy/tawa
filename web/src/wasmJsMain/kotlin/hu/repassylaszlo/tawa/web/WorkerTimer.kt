@file:OptIn(ExperimentalWasmJsInterop::class)

package hu.repassylaszlo.tawa.web

import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.JsAny
import kotlin.js.Promise
import kotlinx.coroutines.await

/**
 * A pause that keeps its time in a hidden tab. The browser slows the page's own timers in a background tab, but a
 * worker's timer is not slowed the same way, so the wait is a timer in a small worker that answers when it is due. Where
 * no worker can be made, the page's own timer is used.
 */
suspend fun sleepInBackground(millis: Long) {
    timerWait(millis.toDouble()).await<JsAny?>()
}

private fun timerWait(millis: Double): Promise<JsAny?> = js(
    """(window.tawaTimer ??= (() => {
        let worker = null;
        const waiting = new Map();
        let next = 0;
        try {
            const source = 'onmessage = (e) => setTimeout(() => postMessage(e.data.id), e.data.ms);';
            worker = new Worker(URL.createObjectURL(new Blob([source], { type: 'text/javascript' })));
            worker.onmessage = (e) => {
                const resolve = waiting.get(e.data);
                waiting.delete(e.data);
                if (resolve) resolve();
            };
        } catch (e) {
            worker = null;
        }
        return {
            wait(ms) {
                return new Promise((resolve) => {
                    if (!worker) {
                        setTimeout(resolve, ms);
                        return;
                    }
                    const id = ++next;
                    waiting.set(id, resolve);
                    worker.postMessage({ id: id, ms: ms });
                });
            },
        };
    })()).wait(millis)""",
)
