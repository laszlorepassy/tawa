package hu.repassylaszlo.tawa.web

import androidx.compose.runtime.Composable
import hu.repassylaszlo.tawa.reminding.SetupChoices
import hu.repassylaszlo.tawa.reminding.SignalSettings
import hu.repassylaszlo.tawa.reminding.SittingCue
import hu.repassylaszlo.tawa.reminding.SittingSignal
import hu.repassylaszlo.tawa.reminding.SittingSignalRow
import hu.repassylaszlo.tawa.reminding.SittingSignals
import hu.repassylaszlo.tawa.reminding.SittingSoundRows
import hu.repassylaszlo.tawa.reminding.sittingSignalLabel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The start and end signal of the browser, the same rows as on the phone: the signal, and the sounds of the start and
 * the end when it chimes. The browser has no vibration, so it only chimes (see [ChimeSignals]).
 */
fun webSignal() = SignalSettings(
    chosen = { setup -> sittingSignalLabel(setup.signal) },
    rows = { editor ->
        SittingSignalRow(editor.setup.signal, onSelect = { editor.change(SetupChoices(signal = it)) })
        if (editor.setup.signal.chimes) SittingSoundRows(editor)
    },
)

/**
 * Makes the open-app signals follow the chosen signal, as the phone does: a sound is heard only if the signal chimes.
 * The browser cannot vibrate, so a vibration is silent here.
 */
class ChimeSignals(private val open: SittingSignals) : SittingSignals by open {
    override fun signalStart(cue: SittingCue) = open.signalStart(cue.asChime())

    override fun mark(cue: SittingCue) {
        if (cue.signal.chimes) open.mark(cue)
    }

    override fun finish(endAt: Long, name: String?, cue: SittingCue) = open.finish(endAt, name, cue.asChime())
}

/** Heard here only if the signal chimes: `isHeardOnPc` is the PC's own switch, and the phone's rule is the signal's. */
private fun SittingCue.asChime(): SittingCue = copy(isHeardOnPc = signal.chimes)

/**
 * Keeps the screen on for the whole running sitting, not only while the timer screen is shown: the wake lock is asked for
 * when the sitting is kept alive, and given back when it ends or is stopped. The browser drops the lock when the page is
 * hidden, and it is asked for again when the page is shown, as long as the sitting runs.
 */
class WakeWhileSitting(private val open: SittingSignals, private val scope: CoroutineScope) : SittingSignals by open {
    private var until: Job? = null

    override fun keepAlive(name: String?, leftMillis: Long) {
        open.keepAlive(name, leftMillis)
        until?.cancel()
        setSittingWake(true)
        until = scope.launch {
            delay(leftMillis)
            setSittingWake(false)
        }
    }

    override fun finish(endAt: Long, name: String?, cue: SittingCue) {
        until?.cancel()
        setSittingWake(false)
        open.finish(endAt, name, cue)
    }

    override fun silence(endAt: Long) {
        until?.cancel()
        setSittingWake(false)
        open.silence(endAt)
    }
}

/** The screen wake lock of the running sitting, kept apart from the timer screen's own (see `KeepScreenOn`). */
private fun setSittingWake(on: Boolean): Unit = js(
    """(() => {
        const wake = window.tawaSittingWake ??= {
            on: false,
            sentinel: null,
            set(on) {
                this.on = on;
                if (on) this.request(); else this.release();
            },
            request() {
                if (!this.on || this.sentinel || !navigator.wakeLock || document.visibilityState !== 'visible') return;
                navigator.wakeLock.request('screen').then((sentinel) => {
                    if (this.on && !this.sentinel) {
                        this.sentinel = sentinel;
                        sentinel.addEventListener('release', () => { if (this.sentinel === sentinel) this.sentinel = null; });
                    } else {
                        sentinel.release();
                    }
                }).catch(() => {});
            },
            release() {
                const sentinel = this.sentinel;
                this.sentinel = null;
                if (sentinel) sentinel.release().catch(() => {});
            },
        };
        if (!wake.listening) {
            wake.listening = true;
            document.addEventListener('visibilitychange', () => wake.request());
        }
        wake.set(on);
    })()""",
)
