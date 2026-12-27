package hu.repassylaszlo.tawa.portability

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val DAY = 24L * 60 * 60 * 1000
private const val NOW = 100 * DAY

class WeeklyBackupDueTest {
    @Test
    fun nothingIsDueWithoutData() {
        assertFalse(weeklyBackupDue(NOW, lastSavedMillis = null, hasData = false))
        assertFalse(weeklyBackupDue(NOW, lastSavedMillis = NOW - 30 * DAY, hasData = false))
    }

    @Test
    fun withDataAndNoBackupYetItIsDue() {
        assertTrue(weeklyBackupDue(NOW, lastSavedMillis = null, hasData = true))
    }

    @Test
    fun aBackupOfLessThanAWeekIsNotDue() {
        assertFalse(weeklyBackupDue(NOW, lastSavedMillis = NOW - 6 * DAY, hasData = true))
        assertFalse(weeklyBackupDue(NOW, lastSavedMillis = NOW, hasData = true))
    }

    @Test
    fun exactlyAWeekIsNotYetMoreThanAWeek() {
        assertFalse(weeklyBackupDue(NOW, lastSavedMillis = NOW - 7 * DAY, hasData = true))
    }

    @Test
    fun moreThanAWeekIsDue() {
        assertTrue(weeklyBackupDue(NOW, lastSavedMillis = NOW - 7 * DAY - 1, hasData = true))
        assertTrue(weeklyBackupDue(NOW, lastSavedMillis = NOW - 20 * DAY, hasData = true))
    }

    @Test
    fun aBackupInTheFutureAfterTheClockWasSetBackIsDue() {
        assertTrue(weeklyBackupDue(NOW, lastSavedMillis = NOW + DAY, hasData = true))
    }

    @Test
    fun aNewUserWithDataIsNotDownloadedAtOnceButCountsTheWeekFromNow() {
        assertEquals(WeeklyDownload.START_COUNT, weeklyDownloadStep(NOW, lastMillis = null, hasData = true))
    }

    @Test
    fun withoutDataNothingIsCountedOrDownloaded() {
        assertEquals(WeeklyDownload.WAIT, weeklyDownloadStep(NOW, lastMillis = null, hasData = false))
    }

    @Test
    fun aWeekAfterTheStartTheBackupIsDownloadedAndNotBefore() {
        assertEquals(WeeklyDownload.WAIT, weeklyDownloadStep(NOW, lastMillis = NOW - 6 * DAY, hasData = true))
        assertEquals(WeeklyDownload.WAIT, weeklyDownloadStep(NOW, lastMillis = NOW - 7 * DAY, hasData = true))
        assertEquals(WeeklyDownload.DOWNLOAD, weeklyDownloadStep(NOW, lastMillis = NOW - 7 * DAY - 1, hasData = true))
    }
}
