package hu.repassylaszlo.tawa.reminding

import android.app.NotificationManager.INTERRUPTION_FILTER_ALARMS
import android.app.NotificationManager.INTERRUPTION_FILTER_ALL
import android.app.NotificationManager.INTERRUPTION_FILTER_PRIORITY
import android.app.NotificationManager.INTERRUPTION_FILTER_UNKNOWN
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private const val ANDROID_14 = 34
private const val ANDROID_15 = 35

class SittingDndTest {
    @Test
    fun `before Android 15 the filter found at the start comes back`() {
        assertEquals(
            INTERRUPTION_FILTER_PRIORITY,
            filterToRestore(ANDROID_14, INTERRUPTION_FILTER_PRIORITY, INTERRUPTION_FILTER_ALARMS),
        )
        assertEquals(
            INTERRUPTION_FILTER_ALL,
            filterToRestore(ANDROID_14, INTERRUPTION_FILTER_UNKNOWN, INTERRUPTION_FILTER_ALARMS),
        )
    }

    @Test
    fun `a filter the owner changed during the sitting is left alone`() {
        assertNull(filterToRestore(ANDROID_14, INTERRUPTION_FILTER_ALL, INTERRUPTION_FILTER_PRIORITY))
    }

    @Test
    fun `from Android 15 only the app's own rule is withdrawn`() {
        assertEquals(
            INTERRUPTION_FILTER_ALL,
            filterToRestore(ANDROID_15, INTERRUPTION_FILTER_PRIORITY, INTERRUPTION_FILTER_ALARMS),
        )
    }
}
