package hu.repassylaszlo.tawa.reminding

import android.app.NotificationManager
import android.app.NotificationManager.INTERRUPTION_FILTER_ALARMS
import android.app.NotificationManager.INTERRUPTION_FILTER_ALL
import android.app.NotificationManager.INTERRUPTION_FILTER_NONE
import android.content.Context
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

private const val POLL_INTERVAL_MS = 50L
private const val POLLS = 100
private const val SETTLE_MS = 500L

/** Do Not Disturb of a real system, set from outside the app as its owner would. */
@RunWith(AndroidJUnit4::class)
class SittingDndInstrumentedTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val manager = context.getSystemService(NotificationManager::class.java)

    @Before
    fun setUp() {
        shell("cmd notification allow_dnd ${context.packageName}")
        SittingDnd.end(context)
        ownerSets("off", INTERRUPTION_FILTER_ALL)
    }

    @After
    fun tearDown() {
        SittingDnd.end(context)
        ownerSets("off", INTERRUPTION_FILTER_ALL)
        shell("cmd notification disallow_dnd ${context.packageName}")
    }

    /** Returns once the command is over. */
    private fun shell(command: String) {
        val output = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
        ParcelFileDescriptor.AutoCloseInputStream(output).use { it.readBytes() }
    }

    private fun ownerSets(mode: String, filter: Int) {
        shell("cmd notification set_dnd $mode")
        awaitFilter(filter)
    }

    private fun awaitFilter(filter: Int) {
        var polls = 0
        while (manager.currentInterruptionFilter != filter && polls++ < POLLS) Thread.sleep(POLL_INTERVAL_MS)
        assertEquals(filter, manager.currentInterruptionFilter)
    }

    /** For a filter that should not change, however late a change of it would show. */
    private fun assertFilterStays(filter: Int) {
        Thread.sleep(SETTLE_MS)
        assertEquals(filter, manager.currentInterruptionFilter)
    }

    private fun begin() = SittingDnd.begin(context, SystemClock.elapsedRealtime() + 60_000)

    @Test
    fun totalSilenceStaysThroughASittingStartedDuringAnother() {
        ownerSets("none", INTERRUPTION_FILTER_NONE)

        begin()
        assertFilterStays(INTERRUPTION_FILTER_NONE)
        begin()
        assertFilterStays(INTERRUPTION_FILTER_NONE)
        SittingDnd.end(context)
        assertFilterStays(INTERRUPTION_FILTER_NONE)
    }

    @Test
    fun aSittingStartedDuringAnotherGivesBackTheFilterFoundByTheFirst() {
        begin()
        awaitFilter(INTERRUPTION_FILTER_ALARMS)
        begin()
        assertFilterStays(INTERRUPTION_FILTER_ALARMS)
        SittingDnd.end(context)
        awaitFilter(INTERRUPTION_FILTER_ALL)
    }
}
