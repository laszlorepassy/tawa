package hu.repassylaszlo.tawa.reminding

/**
 * What a sitting asks of the device: its signals, the end on time, and silence meanwhile. Every `endAt` is on the
 * [hu.repassylaszlo.tawa.core.time.elapsedMillis] clock. For the main thread.
 */
interface SittingSignals {
    fun signalStart(signal: SittingSignal)

    /** Has the end signalled at [endAt] even if the app is closed by then, where the system can do that. */
    fun scheduleEnd(endAt: Long, name: String?)

    /** Has [SittingTimer.mark] called at [at], under the same terms; `null` takes that back. One at a time. */
    fun scheduleMark(at: Long?)

    /** The start after a preparation, or a gong during the sitting. */
    fun mark(signal: SittingSignal)

    /** Keeps the app able to signal the end, for as long as the sitting has [leftMillis] left. */
    fun keepAlive(name: String?, leftMillis: Long)

    /** The sitting that ends at [endAt] is over: signals it, unless that was done, and ends the silence. */
    fun finish(endAt: Long, name: String?, signal: SittingSignal)

    /** No signal for the end at [endAt], nor any before it, and none left if it was given. */
    fun silence(endAt: Long)

    /** Do Not Disturb until [endAt]. */
    fun beginQuiet(endAt: Long)

    fun endQuiet()

    /** For an app start: ends the silence of a sitting whose own end never came. */
    fun endQuietIfOver()
}
