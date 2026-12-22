package hu.repassylaszlo.tawa.scheduling

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.mockk.coEvery
import io.mockk.mockk
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

private const val REPLAN_TIMEOUT_SECONDS = 10L

@RunWith(AndroidJUnit4::class)
class ReplanOnResumeObserverTest {
    private class FakeLifecycleOwner : LifecycleOwner {
        val registry = LifecycleRegistry(this)
        override val lifecycle: Lifecycle get() = registry
    }

    @Test
    fun resumingTheHostReplansThroughTheSameIdempotentEntryPoint() {
        val replanned = CountDownLatch(1)
        val planner = mockk<OccurrencePlanner>()
        coEvery { planner.replanAll() } coAnswers { replanned.countDown() }
        val owner = FakeLifecycleOwner()

        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            owner.registry.addObserver(ReplanOnResumeObserver(planner))
            owner.registry.currentState = Lifecycle.State.RESUMED
        }

        assertTrue(
            "ON_RESUME must re-plan: after an exact-alarm revoke nothing else tells the app its " +
                "alarms are gone",
            replanned.await(REPLAN_TIMEOUT_SECONDS, TimeUnit.SECONDS),
        )
    }

    /** Being visible is not enough: the trigger is `ON_RESUME`. */
    @Test
    fun reachingOnlyStartedDoesNotReplan() {
        val replanned = CountDownLatch(1)
        val planner = mockk<OccurrencePlanner>()
        coEvery { planner.replanAll() } coAnswers { replanned.countDown() }
        val owner = FakeLifecycleOwner()

        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            owner.registry.addObserver(ReplanOnResumeObserver(planner))
            owner.registry.currentState = Lifecycle.State.STARTED
        }
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()

        assertEquals(1L, replanned.count)
    }
}
