package hu.repassylaszlo.tawa.scheduling

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** The system allows no shorter window. */
private const val INEXACT_WINDOW_MS = 10 * 60 * 1000L

/** Exact-alarm scheduling with an inexact-window fallback, for the reminders. */
class AlarmScheduler @Inject constructor(
    private val alarmManager: AlarmManager,
    @ApplicationContext private val context: Context,
) : ReminderAlarms {
    /** Arms [occurrenceId]'s alarm; `true` when it is exact, `false` when only a window could be given. */
    override fun schedule(occurrenceId: Long, atEpochMilli: Long): Boolean {
        val pendingIntent = pendingIntentFor(occurrenceId)
        val exact = canScheduleExactAlarms()
        if (exact) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atEpochMilli, pendingIntent)
        } else {
            alarmManager.setWindow(AlarmManager.RTC_WAKEUP, atEpochMilli, INEXACT_WINDOW_MS, pendingIntent)
        }
        return exact
    }

    /** Takes back [occurrenceId]'s alarm and its notification, whichever there is. */
    override fun cancel(occurrenceId: Long) {
        alarmManager.cancel(pendingIntentFor(occurrenceId))
        context.getSystemService(NotificationManager::class.java)?.cancel(occurrenceId.toInt())
    }

    override fun canScheduleExactAlarms(): Boolean = alarmManager.canScheduleExactAlarms()

    /** The occurrence's id is the request code. */
    private fun pendingIntentFor(occurrenceId: Long): PendingIntent {
        // Not chained: in unit tests the stubbed `Intent` methods return null.
        val intent = Intent(context, ReminderFireReceiver::class.java)
        intent.putExtra(EXTRA_OCCURRENCE_ID, occurrenceId)
        return PendingIntent.getBroadcast(
            context,
            occurrenceId.toInt(),
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    companion object {
        const val EXTRA_OCCURRENCE_ID = "occurrenceId"
    }
}
