package hu.repassylaszlo.tawa.reminding

import android.app.NotificationManager
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.os.SystemClock
import androidx.core.content.edit

private const val PREFERENCES = "sitting_dnd"
private const val KEY_PREVIOUS_FILTER = "previousFilter"
private const val KEY_END_AT = "endAt"

/**
 * Do Not Disturb for the length of one sitting, alarms only, so the end signal (alarm usage) still gets through.
 * The filter found at the start is written to disk before it is replaced: whoever ends the sitting restores
 * it, be it the screen, the end alarm in a fresh process, a reboot, or the next app start.
 */
object SittingDnd {
    fun hasAccess(context: Context): Boolean = manager(context).isNotificationPolicyAccessGranted

    /** [endAt] is on the `SystemClock.elapsedRealtime()` clock. */
    fun begin(context: Context, endAt: Long) {
        if (!hasAccess(context)) return
        val stored = preferences(context)
        val current = manager(context).currentInterruptionFilter
        stored.edit(commit = true) {
            // During another sitting the current one may be that sitting's own.
            if (!stored.contains(KEY_PREVIOUS_FILTER)) putInt(KEY_PREVIOUS_FILTER, current)
            putLong(KEY_END_AT, endAt)
        }
        // Total silence is stricter already; replacing it would let more through.
        if (current != NotificationManager.INTERRUPTION_FILTER_NONE) {
            manager(context).setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALARMS)
        }
    }

    fun end(context: Context) {
        val stored = preferences(context)
        if (!stored.contains(KEY_PREVIOUS_FILTER)) return
        val previous = stored.getInt(KEY_PREVIOUS_FILTER, NotificationManager.INTERRUPTION_FILTER_ALL)
        if (hasAccess(context)) {
            val current = manager(context).currentInterruptionFilter
            filterToRestore(Build.VERSION.SDK_INT, previous, current)?.let(manager(context)::setInterruptionFilter)
        }
        stored.edit(commit = true) { clear() }
    }

    /** For an app start: ends a sitting whose own end never came, for example after a force stop. */
    fun endIfOver(context: Context) {
        val endAt = preferences(context).getLong(KEY_END_AT, Long.MAX_VALUE)
        if (endAt <= SystemClock.elapsedRealtime()) end(context)
    }

    private fun manager(context: Context) = context.getSystemService(NotificationManager::class.java)

    private fun preferences(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
}

/** What to set when a sitting ends, or `null` to leave the filter alone. */
internal fun filterToRestore(sdk: Int, previous: Int, current: Int): Int? = when {
    sdk >= Build.VERSION_CODES.VANILLA_ICE_CREAM -> NotificationManager.INTERRUPTION_FILTER_ALL
    current != NotificationManager.INTERRUPTION_FILTER_ALARMS -> null
    previous == NotificationManager.INTERRUPTION_FILTER_UNKNOWN -> NotificationManager.INTERRUPTION_FILTER_ALL
    else -> previous
}
