package hu.repassylaszlo.tawa.reminding

import android.content.Context
import android.media.MediaPlayer
import android.os.SystemClock
import dagger.hilt.android.qualifiers.ApplicationContext
import hu.repassylaszlo.tawa.core.time.TimeProvider
import java.time.temporal.ChronoField
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

private const val MAX_WAIT_MILLIS = 1000L

/**
 * Starts and stops the one countdown the app can run, whichever screen asks for it: the reminder's
 * [TimerActivity], a reminder time on Today, or the Timer tab. The start chime sounds here, the end is
 * [TimerEndAlarm]'s, and Do Not Disturb lasts as long as the sitting if the owner asked for it.
 */
@Singleton
class SittingTimer @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val store: SittingStore,
    private val settings: SittingSettingsStore,
    private val timeProvider: TimeProvider,
    private val recorder: SittingRecorder,
) {
    private var startChime: MediaPlayer? = null

    /**
     * Replaces whatever is running, as if that had been stopped. [date] is the day the sitting belongs to, if
     * not the present one.
     */
    suspend fun start(
        length: Int,
        name: String? = null,
        slot: SittingSlot? = null,
        recorded: Boolean = false,
        date: String? = null,
    ): Sitting {
        val doNotDisturb = settings.currentDoNotDisturb()
        val start = timeProvider.now().atZone(timeProvider.zone())
        val sitting = Sitting(
            endAt = SystemClock.elapsedRealtime() + length.minutes.inWholeMilliseconds,
            boot = store.boot,
            minutes = length,
            date = date ?: start.toLocalDate().toString(),
            startMinute = start.get(ChronoField.MINUTE_OF_DAY),
            name = name,
            slot = slot,
            recorded = recorded,
        )
        store.running.value?.let(::keepMinutes)
        store.setRunning(sitting)
        TimerEndAlarm.schedule(context, sitting.endAt, name)
        if (doNotDisturb) SittingDnd.begin(context, sitting.endAt)
        playStartChime()
        return sitting
    }

    /**
     * Signals and records the end of every sitting while a screen is open, on time even where the end alarm
     * may come late. The wait is cut up because `delay()` does not count the time the phone sleeps, and the
     * sitting's clock does.
     */
    suspend fun followToEnd() {
        // What ended without the app: nothing is left to signal.
        recorder.settle()
        store.running.collectLatest { sitting ->
            if (sitting == null) return@collectLatest
            while (!sitting.isOver) {
                delay((sitting.endAt - SystemClock.elapsedRealtime()).coerceIn(1L, MAX_WAIT_MILLIS))
            }
            TimerEndAlarm.finish(context, sitting.endAt, sitting.name)
            recorder.settle()
        }
    }

    /** For an app start: the end alarm does not survive a force stop. */
    fun resume() {
        val running = store.running.value
        if (running == null || running.isOver) {
            recorder.settleSoon()
        } else {
            TimerEndAlarm.schedule(context, running.endAt, running.name)
        }
        SittingDnd.endIfOver(context)
    }

    /** The phone is being turned off: keeps the sitting so far, to be recorded at the next app start. */
    fun keepForRestart() {
        val running = store.running.value ?: return
        store.setInterrupted(if (running.isOver) running else running.interruptedNow())
        store.setRunning(null)
    }

    /**
     * Ends the sitting that ends at [endAt]: only its minutes so far are recorded, no time is answered. One
     * that is over keeps its place until [SittingRecorder.settle], and only its end signal is cleared away.
     */
    fun stop(endAt: Long) {
        val running = store.running.value
        if (running != null && running.endAt != endAt) return
        if (running?.isOver != true) {
            running?.let(::keepMinutes)
            store.setRunning(null)
        }
        TimerEndAlarm.silence(context, endAt)
        SittingDnd.end(context)
        startChime?.release()
        startChime = null
    }

    private fun keepMinutes(running: Sitting) {
        store.setInterrupted(running.interruptedNow() ?: return)
        recorder.settleSoon()
    }

    private fun playStartChime() {
        startChime?.release()
        startChime = createChime(context)
        startChime?.start()
    }
}
