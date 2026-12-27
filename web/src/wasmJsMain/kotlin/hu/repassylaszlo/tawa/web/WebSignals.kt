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
