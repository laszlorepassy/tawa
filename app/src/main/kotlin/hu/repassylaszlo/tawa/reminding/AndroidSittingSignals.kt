package hu.repassylaszlo.tawa.reminding

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import hu.repassylaszlo.tawa.core.time.TimeProvider
import javax.inject.Inject

/**
 * The phone's [SittingSignals]: [TimerEndAlarm], [SittingMarkAlarm], [SittingService], [SignalPlayer] and [SittingDnd].
 */
class AndroidSittingSignals @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val timeProvider: TimeProvider,
) : SittingSignals {
    override fun signalStart(cue: SittingCue) = SignalPlayer.play(context, cue)

    override fun scheduleEnd(endAt: Long, name: String?) = TimerEndAlarm.schedule(context, endAt, name)

    override fun scheduleMark(at: Long?) = SittingMarkAlarm.schedule(context, at)

    override fun mark(cue: SittingCue) = SignalPlayer.play(context, cue)

    override fun keepAlive(name: String?, leftMillis: Long) =
        SittingService.start(context, name, endAt = timeProvider.now().toEpochMilliseconds() + leftMillis)

    override fun finish(endAt: Long, name: String?, cue: SittingCue) =
        TimerEndAlarm.finish(context, endAt, name, cue)

    override fun silence(endAt: Long) {
        SittingMarkAlarm.schedule(context, at = null)
        TimerEndAlarm.silence(context, endAt)
    }

    override fun beginQuiet(endAt: Long) = SittingDnd.begin(context, endAt)

    override fun endQuiet() = SittingDnd.end(context)

    override fun endQuietIfOver() = SittingDnd.endIfOver(context)
}
