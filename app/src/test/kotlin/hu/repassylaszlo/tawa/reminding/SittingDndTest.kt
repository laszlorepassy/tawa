package hu.repassylaszlo.tawa.reminding

import android.app.NotificationManager
import android.app.NotificationManager.INTERRUPTION_FILTER_ALARMS
import android.app.NotificationManager.INTERRUPTION_FILTER_ALL
import android.app.NotificationManager.INTERRUPTION_FILTER_NONE
import android.app.NotificationManager.INTERRUPTION_FILTER_PRIORITY
import android.app.NotificationManager.INTERRUPTION_FILTER_UNKNOWN
import android.content.Context
import android.content.SharedPreferences
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private const val ANDROID_14 = 34
private const val ANDROID_15 = 35

/** A phone before Android 15, where the app sets the one filter there is, and not a rule of its own. */
private class Phone(var filter: Int) {
    private val stored = mutableMapOf<String, Any>()

    private val editor: SharedPreferences.Editor = mockk {
        every { putInt(any(), any()) } answers { this@mockk.also { stored[firstArg()] = secondArg<Int>() } }
        every { putLong(any(), any()) } answers { this@mockk.also { stored[firstArg()] = secondArg<Long>() } }
        every { clear() } answers { this@mockk.also { stored.clear() } }
        every { commit() } returns true
    }

    private val manager: NotificationManager = mockk {
        every { isNotificationPolicyAccessGranted } returns true
        every { currentInterruptionFilter } answers { filter }
        every { setInterruptionFilter(any()) } answers { filter = firstArg() }
    }

    val context: Context = mockk {
        every { getSystemService(NotificationManager::class.java) } returns manager
        every { getSharedPreferences(any(), any()) } returns mockk {
            every { contains(any()) } answers { firstArg<String>() in stored }
            every { getInt(any(), any()) } answers { stored[firstArg()] as Int? ?: secondArg() }
            every { edit() } returns editor
        }
    }
}

class SittingDndTest {
    @Test
    fun `total silence stays through a sitting started during another`() {
        val phone = Phone(INTERRUPTION_FILTER_NONE)

        SittingDnd.begin(phone.context, endAt = 1)
        SittingDnd.begin(phone.context, endAt = 2)
        assertEquals(INTERRUPTION_FILTER_NONE, phone.filter)

        SittingDnd.end(phone.context)
        assertEquals(INTERRUPTION_FILTER_NONE, phone.filter)
    }

    @Test
    fun `the filter found by the first of two sittings comes back`() {
        val phone = Phone(INTERRUPTION_FILTER_PRIORITY)

        SittingDnd.begin(phone.context, endAt = 1)
        SittingDnd.begin(phone.context, endAt = 2)
        assertEquals(INTERRUPTION_FILTER_ALARMS, phone.filter)

        SittingDnd.end(phone.context)
        assertEquals(INTERRUPTION_FILTER_PRIORITY, phone.filter)
    }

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
