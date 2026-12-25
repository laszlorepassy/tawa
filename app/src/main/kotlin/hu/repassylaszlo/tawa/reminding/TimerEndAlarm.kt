package hu.repassylaszlo.tawa.reminding

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private const val EXTRA_NAME = "name"
private const val EXTRA_END_AT = "endAt"

/**
 * The end of a meditation: its signal and notification, on an alarm that fires even with the phone locked. Where
 * the alarm may come late, a running app is first; [finish] signals once for both. For the main thread.
 */
object TimerEndAlarm {
    /** The end that was signalled or silenced last. */
    private val handled = AtomicLong(-1L)

    /** [endAt] is on the `SystemClock.elapsedRealtime()` clock. */
    fun schedule(context: Context, endAt: Long, name: String? = null) {
        cancel(context)
        val alarms = context.getSystemService(AlarmManager::class.java)
        val operation = operation(context, name, endAt)
        if (alarms.canScheduleExactAlarms()) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, endAt, operation)
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, endAt, operation)
        }
    }

    /** The sitting that ends at [endAt] is over: signals it, unless that was done, and ends its Do Not Disturb. */
    fun finish(context: Context, endAt: Long, name: String?, cue: SittingCue) {
        if (handled.getAndSet(endAt) == endAt) return
        cancelAlarm(context)
        signal(context, name, cue)
        SittingDnd.end(context)
    }

    /** No signal for the end at [endAt], and none left on screen if it was given. */
    fun silence(context: Context, endAt: Long) {
        handled.set(endAt)
        SittingService.stop()
        cancel(context)
    }

    private fun cancel(context: Context) {
        cancelAlarm(context)
        SignalPlayer.stop()
        context.getSystemService(NotificationManager::class.java).cancel(SittingNotifications.END_ID)
    }

    /**
     * One alarm at a time: the extras do not tell `PendingIntent`s apart. They must not be replaced here, as the alarm
     * may be on its way already.
     */
    private fun cancelAlarm(context: Context) {
        val intent = Intent(context, TimerEndReceiver::class.java)
        PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
            ?.let(context.getSystemService(AlarmManager::class.java)::cancel)
    }

    /** Without the service nothing the app plays is heard; the system plays the sound of a notification. */
    internal fun signal(context: Context, name: String?, cue: SittingCue) {
        if (SittingService.signalEnd(name, cue)) return
        val notification = SittingNotifications.end(context, name, cue.sound.takeIf { cue.signal.chimes })
        context.getSystemService(NotificationManager::class.java).notify(SittingNotifications.END_ID, notification)
        if (cue.signal.vibrates) SignalPlayer.vibrate(context)
    }

    private fun operation(context: Context, name: String?, endAt: Long): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, TimerEndReceiver::class.java).putExtra(EXTRA_NAME, name).putExtra(EXTRA_END_AT, endAt),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
}

/**
 * Runs even when the countdown's process is gone, so it is also what ends [SittingDnd] for certain, and what
 * records a sitting that ends with the app closed.
 */
@AndroidEntryPoint
class TimerEndReceiver : BroadcastReceiver() {
    @Inject lateinit var sittingRecorder: SittingRecorder

    @Inject lateinit var sittingStore: SittingStore

    @Inject lateinit var settings: SittingSettingsStore

    // A receiver has no scope of its own to inject one into; see RescheduleReceivers.
    @Suppress("InjectDispatcher")
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.Main).launch {
            try {
                val endAt = intent.getLongExtra(EXTRA_END_AT, 0L)
                val sitting = sittingStore.running.value?.takeIf { it.endAt == endAt }
                TimerEndAlarm.finish(
                    context,
                    endAt = endAt,
                    name = intent.getStringExtra(EXTRA_NAME),
                    cue = settings.setupOf(sitting).cue(SittingMoment.END),
                )
                sittingRecorder.settle()
            } finally {
                pendingResult.finish()
            }
        }
    }
}
