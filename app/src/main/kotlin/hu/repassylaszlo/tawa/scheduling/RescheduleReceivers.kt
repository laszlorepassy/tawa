package hu.repassylaszlo.tawa.scheduling

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.AndroidEntryPoint
import hu.repassylaszlo.tawa.core.time.CurrentDateSource
import hu.repassylaszlo.tawa.reminding.SittingDnd
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private const val DATE_CHANGED_SWEEP_WORK_NAME = "midnight-sweep-on-date-changed"

private const val TAG = "RescheduleReceivers"

/** What every receiver below does; `goAsync()` keeps the broadcast alive meanwhile. */
private fun BroadcastReceiver.replanAsync(planner: OccurrencePlanner) {
    val pendingResult = goAsync()
    CoroutineScope(Dispatchers.IO).launch {
        try {
            planner.replanAll()
        } catch (expectedFailure: Exception) {
            Log.w(TAG, "Reminders could not be re-armed on this trigger", expectedFailure)
        } finally {
            pendingResult.finish()
        }
    }
}

/**
 * Alarms do not survive a reboot. `LOCKED_BOOT_COMPLETED` would be too early: the database cannot be read before the
 * first unlock.
 */
@AndroidEntryPoint
class BootReceiver : BroadcastReceiver() {
    @Inject lateinit var occurrencePlanner: OccurrencePlanner

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        // A reboot ends any sitting in progress: its end alarm is gone too.
        SittingDnd.end(context)
        replanAsync(occurrencePlanner)
    }
}

/** Alarms do not survive this app's own update either. */
@AndroidEntryPoint
class PackageReplacedReceiver : BroadcastReceiver() {
    @Inject lateinit var occurrencePlanner: OccurrencePlanner

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        replanAsync(occurrencePlanner)
    }
}

/** A reminder is due at a time of day, so its alarm moves with the clock and the time zone, as does the day itself. */
@AndroidEntryPoint
class TimeChangeReceiver : BroadcastReceiver() {
    @Inject lateinit var occurrencePlanner: OccurrencePlanner

    @Inject lateinit var dates: CurrentDateSource

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in ALLOWED_ACTIONS) return
        dates.refresh()
        replanAsync(occurrencePlanner)
        if (intent.action == Intent.ACTION_DATE_CHANGED) enqueueMidnightSweep(context)
    }

    private fun enqueueMidnightSweep(context: Context) {
        WorkManager.getInstance(context).enqueueUniqueWork(
            DATE_CHANGED_SWEEP_WORK_NAME,
            ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<MidnightSweepWorker>().build(),
        )
    }

    companion object {
        val ALLOWED_ACTIONS: Set<String> = setOf(
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
        )
    }
}

/** Makes the armed alarms exact as soon as that is allowed. */
@AndroidEntryPoint
class ExactAlarmPermissionReceiver : BroadcastReceiver() {
    @Inject lateinit var occurrencePlanner: OccurrencePlanner

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED) return
        replanAsync(occurrencePlanner)
    }
}
