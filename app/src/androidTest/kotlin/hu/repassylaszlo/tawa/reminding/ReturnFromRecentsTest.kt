package hu.repassylaszlo.tawa.reminding

import android.app.Activity
import android.app.Instrumentation
import android.content.Context
import android.content.Intent
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.WorkManager
import hu.repassylaszlo.tawa.TawaApplication
import hu.repassylaszlo.tawa.core.ui.MainActivity
import hu.repassylaszlo.tawa.core.ui.isFromRecents
import hu.repassylaszlo.tawa.domain.model.DEFAULT_TIMER_MINUTES
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

private const val OCCURRENCE_ID = 9201L
private const val POLL_INTERVAL_MS = 50L
private const val POLLS_UNTIL_ANSWERED = 100
private const val POLLS_WITHOUT_ANSWER = 40

/**
 * After Back, the recent apps start a reminder's screen anew with the "Yes" it was first opened by. That answer must
 * not be given again.
 */
@RunWith(AndroidJUnit4::class)
class ReturnFromRecentsTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val application = ApplicationProvider.getApplicationContext<TawaApplication>()
    private val workManager = WorkManager.getInstance(application)

    /** Holds the main screen back, and counts how many times it was asked for. */
    private val main = Instrumentation.ActivityMonitor(MainActivity::class.java.name, null, true)

    /** What a new process would find on the disk. */
    private val running: Sitting?
        get() = SittingStore(SittingPreferences(application)).running.value

    @Before
    fun setUp() {
        clear()
        instrumentation.addMonitor(main)
    }

    @After
    fun tearDown() {
        instrumentation.removeMonitor(main)
        clear()
    }

    private fun clear() {
        running?.let { application.sittingTimer.stop(it.endAt) }
        workManager.cancelUniqueWork(WORK_NAME).result.get()
        workManager.pruneWork().result.get()
    }

    private fun yes(screen: Class<out Activity>, fromRecents: Boolean) = Intent(application as Context, screen)
        .setAction(ActionIntentContract.ACTION_YES)
        .putExtra(ActionIntentContract.EXTRA_OCCURRENCE_ID, OCCURRENCE_ID)
        .addFlags(if (fromRecents) Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY else 0)

    /** Whether the answer was enqueued within [polls]: the broadcast that does it is asynchronous. */
    private fun isAnswered(polls: Int): Boolean {
        repeat(polls) {
            if (workManager.getWorkInfosForUniqueWork(WORK_NAME).get().isNotEmpty()) return true
            Thread.sleep(POLL_INTERVAL_MS)
        }
        return false
    }

    /** The other tests here would prove nothing if this did not hold. */
    @Test
    fun yesOnANotificationRecordsTheAnswerAndStartsASitting() {
        ActivityScenario.launch<TimerActivity>(yes(TimerActivity::class.java, fromRecents = false)).use {
            assertTrue(isAnswered(POLLS_UNTIL_ANSWERED))
            var polls = 0
            while (running == null && polls++ < POLLS_UNTIL_ANSWERED) Thread.sleep(POLL_INTERVAL_MS)
            assertEquals(DEFAULT_TIMER_MINUTES, running?.minutes)
            assertEquals(0, main.hits)
        }
    }

    @Test
    fun aRunningSittingIsShownAgainAsItIs() {
        val started = runBlocking { application.sittingTimer.start(SittingPlan(minutes = 7, name = "Meditate")) }

        ActivityScenario.launch<TimerActivity>(yes(TimerActivity::class.java, fromRecents = true)).use { scenario ->
            scenario.onActivity { assertTrue(it.intent.isFromRecents()) }
            assertTrue(!isAnswered(POLLS_WITHOUT_ANSWER))
            assertEquals(Lifecycle.State.RESUMED, scenario.state)
            assertEquals(started, running)
            assertEquals(0, main.hits)
        }
        assertEquals(started, running)
    }

    @Test
    fun withTheSittingOverTheMainScreenOpensInstead() {
        ActivityScenario.launch<TimerActivity>(yes(TimerActivity::class.java, fromRecents = true)).use { scenario ->
            assertTrue(!isAnswered(POLLS_WITHOUT_ANSWER))
            assertNull(running)
            assertEquals(Lifecycle.State.DESTROYED, scenario.state)
            assertEquals(1, main.hits)
        }
    }

    @Test
    fun theNumberOfMalasIsNotAskedAgain() {
        ActivityScenario.launch<MalaCountActivity>(yes(MalaCountActivity::class.java, fromRecents = true)).use {
            assertEquals(Lifecycle.State.DESTROYED, it.state)
            assertEquals(1, main.hits)
        }
    }

    private companion object {
        const val WORK_NAME = "answer-$OCCURRENCE_ID"
    }
}
