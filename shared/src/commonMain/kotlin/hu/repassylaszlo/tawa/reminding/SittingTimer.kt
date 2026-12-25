package hu.repassylaszlo.tawa.reminding

import hu.repassylaszlo.tawa.core.time.TimeProvider
import hu.repassylaszlo.tawa.core.time.elapsedMillis
import java.time.temporal.ChronoField
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val MAX_WAIT_MILLIS = 1000L

/** A gong later than this, as after a PC that slept, would only mislead. */
private const val MAX_MARK_DELAY_MILLIS = 60_000L

/**
 * Starts and stops the one countdown the app can run, whichever screen asks for it: the reminder's
 * "Yes", a reminder time on Today, or the Timer screen. The start is signalled here, the end is
 * [SittingSignals]', and Do Not Disturb lasts as long as the sitting if the owner asked for it.
 */
@Singleton
class SittingTimer @Inject constructor(
    private val signals: SittingSignals,
    private val store: SittingStore,
    private val settings: SittingSettingsStore,
    private val timeProvider: TimeProvider,
    private val recorder: SittingRecorder,
) {
    /** The gong before the end that was given last. */
    private val marked = AtomicLong(-1L)

    private val beginning = Mutex()

    /** Starts [plan] at once or, with an opening text, has that shown first; see [begin]. */
    suspend fun open(plan: SittingPlan): Sitting? {
        if (settings.texts.first()[SittingText.OPENING]?.isShown != true) return start(plan)
        store.setOpening(plan)
        return null
    }

    /** The opening text was read: starts the sitting that waited for it, once. */
    suspend fun begin(): Sitting? = beginning.withLock { store.opening.value?.let { start(it) } }

    /**
     * Replaces whatever is running, as if that had been stopped. With a preparation, the sitting itself begins only
     * after that.
     */
    suspend fun start(plan: SittingPlan): Sitting {
        val doNotDisturb = settings.currentDoNotDisturb()
        val preparation = settings.preparationSeconds.first().seconds
        val interval = settings.intervalGong.first()
        val start = timeProvider.now().plusMillis(preparation.inWholeMilliseconds).atZone(timeProvider.zone())
        val startAt = elapsedMillis() + preparation.inWholeMilliseconds
        val isPrepared = preparation.isPositive()
        val sitting = Sitting(
            endAt = startAt + plan.minutes.minutes.inWholeMilliseconds,
            boot = store.boot,
            minutes = plan.minutes,
            date = plan.date ?: start.toLocalDate().toString(),
            startMinute = start.get(ChronoField.MINUTE_OF_DAY),
            name = plan.name,
            slot = plan.slot,
            recorded = plan.recorded,
            marks = sittingMarks(startAt, plan.minutes, interval, isPrepared),
            prepared = isPrepared,
            practiceId = plan.practiceId,
        )
        store.running.value?.let(::keepMinutes)
        store.setRunning(sitting)
        signals.scheduleEnd(sitting.endAt, plan.name)
        signals.scheduleMark(sitting.marks.firstOrNull())
        if (doNotDisturb) signals.beginQuiet(sitting.endAt)
        if (!isPrepared) signals.signalStart(settings.currentCue(SittingMoment.START))
        return sitting
    }

    /**
     * Keeps the app alive for every sitting, and signals and records its end while a screen exists, on time even
     * where the end alarm may come late. The wait is cut up because `delay()` does not count the time the phone
     * sleeps, and the sitting's clock does.
     */
    suspend fun followToEnd() {
        // What ended without the app: nothing is left to signal.
        recorder.settle()
        store.running.collectLatest { sitting ->
            if (sitting == null) return@collectLatest
            val left = sitting.endAt - elapsedMillis()
            if (left > 0) signals.keepAlive(sitting.name, left)
            sitting.marks.filter { it > elapsedMillis() }.forEach {
                waitUntil(it)
                mark(it)
            }
            waitUntil(sitting.endAt)
            signals.finish(sitting.endAt, sitting.name, settings.currentCue(SittingMoment.END))
            recorder.settle()
        }
    }

    @Suppress("RedundantSuspendModifier")
    private suspend fun waitUntil(at: Long) {
        while (elapsedMillis() < at) delay((at - elapsedMillis()).coerceIn(1L, MAX_WAIT_MILLIS))
    }

    /**
     * Gives the gong of the running sitting that is due at [at], and has the next one scheduled. Both the alarm and
     * [followToEnd] report it; the first one counts.
     */
    suspend fun mark(at: Long) {
        val sitting = store.running.value?.takeIf { at in it.marks } ?: return
        if (marked.getAndUpdate { maxOf(it, at) } >= at) return
        signals.scheduleMark(sitting.marks.firstOrNull { it > at })
        if (elapsedMillis() - at <= MAX_MARK_DELAY_MILLIS) signals.mark(settings.currentCue(SittingMoment.START))
    }

    /** For an app start: the end alarm does not survive a force stop. */
    fun resume() {
        val running = store.running.value
        if (running == null || running.isOver) {
            recorder.settleSoon()
        } else {
            signals.scheduleEnd(running.endAt, running.name)
            signals.scheduleMark(running.marks.firstOrNull { it > elapsedMillis() })
        }
        signals.endQuietIfOver()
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
            // Also without minutes to record: a reminder may be waiting for the end.
            recorder.settleSoon()
        }
        signals.silence(endAt)
        signals.endQuiet()
    }

    private fun keepMinutes(running: Sitting) {
        store.setInterrupted(running.interruptedNow() ?: return)
        recorder.settleSoon()
    }
}
