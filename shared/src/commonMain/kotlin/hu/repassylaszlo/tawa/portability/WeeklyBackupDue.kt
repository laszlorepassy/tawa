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

/** What a check of the weekly download does: nothing, start counting the week, or download the backup. */
enum class WeeklyDownload { WAIT, START_COUNT, DOWNLOAD }

/**
 * What a check of the weekly download does. A new user is not downloaded at once: when there is data and no backup was
 * made or tried before ([lastMillis] is `null`), the week is counted from this check.
 */
fun weeklyDownloadStep(nowMillis: Long, lastMillis: Long?, hasData: Boolean): WeeklyDownload = when {
    !hasData -> WeeklyDownload.WAIT
    lastMillis == null -> WeeklyDownload.START_COUNT
    weeklyBackupDue(nowMillis, lastMillis, hasData = true) -> WeeklyDownload.DOWNLOAD
    else -> WeeklyDownload.WAIT
}
