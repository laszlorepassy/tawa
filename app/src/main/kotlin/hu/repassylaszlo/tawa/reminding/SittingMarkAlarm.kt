package hu.repassylaszlo.tawa.reminding

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private const val EXTRA_AT = "at"

/** The next gong before a sitting's end, on an alarm of its own beside [TimerEndAlarm]'s. For the main thread. */
object SittingMarkAlarm {
    /** [at] is on the `SystemClock.elapsedRealtime()` clock; `null` only cancels. */
    fun schedule(context: Context, at: Long?) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val intent = Intent(context, SittingMarkReceiver::class.java)
        if (at == null) {
            PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
                ?.let(alarms::cancel)
            return
        }
        val operation = PendingIntent.getBroadcast(
            context, 0, intent.putExtra(EXTRA_AT, at),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (alarms.canScheduleExactAlarms()) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, operation)
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, operation)
        }
    }
}

/** What an open app may already have done; see [SittingTimer.mark]. */
@AndroidEntryPoint
class SittingMarkReceiver : BroadcastReceiver() {
    @Inject lateinit var sittingTimer: SittingTimer

    // A receiver has no scope of its own to inject one into; see RescheduleReceivers.
    @Suppress("InjectDispatcher")
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.Main).launch {
            try {
                sittingTimer.mark(intent.getLongExtra(EXTRA_AT, 0L))
            } finally {
                pendingResult.finish()
            }
        }
    }
}
