package hu.repassylaszlo.tawa.reminding

import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Well under the shortest time after which the system turns the screen off. */
private val AWAKE_PERIOD = 25.seconds

/**
 * The signals of an app that is only open while the sitting runs (the desktop, and the web): the gong, and only while
 * the app runs. [gong] is the platform's sound; [keepAwake] tells the system that the device is in use, once. Vibration
 * and Do Not Disturb are the phone's, so they are not here.
 */
class OpenAppSittingSignals(
    private val gong: SoundPreview,
    private val scope: CoroutineScope,
    private val keepAwake: () -> Unit,
) : SittingSignals {
    private var awake: Job? = null

    /** The app and the open timer screen both report the end. */
    private var finished = 0L

    override fun signalStart(cue: SittingCue) {
        if (cue.isHeardOnPc) gong.play(cue.sound)
    }

    override fun scheduleEnd(endAt: Long, name: String?) = Unit

    override fun scheduleMark(at: Long?) = Unit

    /** Turned on by itself, so it does not matter whether the start and the end are heard. */
    override fun mark(cue: SittingCue) = gong.play(cue.sound)

    override fun keepAlive(name: String?, leftMillis: Long) {
        awake?.cancel()
        awake = scope.launch {
            withTimeoutOrNull(leftMillis.milliseconds) {
                while (true) {
                    keepAwake()
                    delay(AWAKE_PERIOD)
                }
            }
        }
    }

    override fun finish(endAt: Long, name: String?, cue: SittingCue) {
        if (finished == endAt) return
        finished = endAt
        signalStart(cue)
    }

    override fun silence(endAt: Long) {
        finished = endAt
        awake?.cancel()
        gong.stop()
    }

    override fun beginQuiet(endAt: Long) = Unit

    override fun endQuiet() = Unit

    override fun endQuietIfOver() = Unit
}
