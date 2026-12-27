@file:OptIn(ExperimentalWasmJsInterop::class)

package hu.repassylaszlo.tawa.core.ui.platform

import kotlin.js.ExperimentalWasmJsInterop

/**
 * Asks the browser to keep the screen on (the Screen Wake Lock API). The lock is held while some screen asks for it,
 * and asked for again when the page is shown again, as the browser drops it when the page is hidden. Where the browser
 * has no such lock, nothing happens.
 */
internal fun holdScreen(): Unit = js(
    """(() => {
        const wake = window.tawaWake ??= {
            holds: 0,
            sentinel: null,
            request() {
                if (this.holds === 0 || this.sentinel || !navigator.wakeLock || document.visibilityState !== 'visible') return;
                navigator.wakeLock.request('screen').then(sentinel => {
                    if (this.holds > 0 && !this.sentinel) {
                        this.sentinel = sentinel;
                        sentinel.addEventListener('release', () => { if (this.sentinel === sentinel) this.sentinel = null; });
                    } else {
                        sentinel.release();
                    }
                }).catch(() => {});
            },
            release() {
                this.holds = Math.max(0, this.holds - 1);
                if (this.holds === 0 && this.sentinel) {
                    this.sentinel.release().catch(() => {});
                    this.sentinel = null;
                }
            },
        };
        if (!wake.listening) {
            wake.listening = true;
            document.addEventListener('visibilitychange', () => wake.request());
        }
        wake.holds++;
        wake.request();
    })()""",
)

internal fun releaseScreen(): Unit = js("(() => { if (window.tawaWake) window.tawaWake.release(); })()")
