package hu.repassylaszlo.tawa.portability

import kotlin.time.Duration.Companion.days

private val WEEK_MILLIS = 7.days.inWholeMilliseconds

/**
 * Whether the weekly backup is due: there is something to back up, and the last backup was saved more than a week ago
 * ([lastSavedMillis] is epoch milliseconds, `null` when none was saved yet). A last backup that is in the future, as
 * after the clock was set back, counts as due, as it does for the backups to a folder.
 */
fun weeklyBackupDue(nowMillis: Long, lastSavedMillis: Long?, hasData: Boolean): Boolean {
    if (!hasData) return false
    val last = lastSavedMillis ?: return true
    if (nowMillis < last) return true
    return nowMillis - last > WEEK_MILLIS
}
