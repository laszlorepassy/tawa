package hu.repassylaszlo.tawa.scheduling

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import io.mockk.mockk
import java.util.concurrent.TimeUnit
import kotlin.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

private const val RECONCILE_PERIOD_HOURS = 1L

@RunWith(AndroidJUnit4::class)
class WorkSchedulerTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val timeProvider = FakeTimeProvider(Instant.parse("2026-09-02T00:05:00Z"))
    private val occurrenceResolver = mockk<OccurrenceResolver>(relaxed = true)

    private val scheduler = WorkScheduler(context, RECONCILE_PERIOD_HOURS)
    private lateinit var workManager: WorkManager

    /** Stands in for `HiltWorkerFactory`. */
    private val workerFactory = object : WorkerFactory() {
        override fun createWorker(appContext: Context, workerClassName: String, workerParameters: WorkerParameters) =
            when (workerClassName) {
                ReconcileWorker::class.java.name ->
                    ReconcileWorker(appContext, workerParameters, occurrenceResolver, mockk(relaxed = true), timeProvider,
                        mockk(relaxed = true), mockk(relaxed = true), mockk(relaxed = true))
                else -> null
            }
    }

    @Before
    fun setUp() {
        WorkManagerTestInitHelper.initializeTestWorkManager(
            context,
            Configuration.Builder().setExecutor(SynchronousExecutor()).setWorkerFactory(workerFactory).build(),
        )
        workManager = WorkManager.getInstance(context)
    }

    @Test
    fun reconcileWorkStaysPeriodicOnItsConfiguredPeriodAcrossColdStarts() {
        val expectedPeriodMs = TimeUnit.HOURS.toMillis(RECONCILE_PERIOD_HOURS)

        scheduler.scheduleAll()
        assertEquals(expectedPeriodMs, reconcileInfo().periodicityInfo?.repeatIntervalMillis)

        scheduler.scheduleAll()

        val reconcile = reconcileInfo()
        assertEquals(expectedPeriodMs, reconcile.periodicityInfo?.repeatIntervalMillis)
        assertNotEquals(
            "the hourly correctness net must never be left cancelled",
            WorkInfo.State.CANCELLED,
            reconcile.state,
        )
        assertNotEquals("the hourly correctness net must never be left failed", WorkInfo.State.FAILED, reconcile.state)
    }

    /** After an update its worker does not even exist. */
    @Test
    fun theMidnightWorkOfAnEarlierVersionIsCancelled() {
        FORMER_WORK_NAMES.forEach { name ->
            val request = OneTimeWorkRequestBuilder<FormerWorker>().setInitialDelay(1, TimeUnit.DAYS).build()
            workManager.enqueueUniqueWork(name, ExistingWorkPolicy.KEEP, request).result.get()
            assertEquals(WorkInfo.State.ENQUEUED, workInfo(name).state)
        }

        scheduler.scheduleAll()

        FORMER_WORK_NAMES.forEach { assertEquals(WorkInfo.State.CANCELLED, workInfo(it).state) }
        assertNotEquals(WorkInfo.State.CANCELLED, reconcileInfo().state)
    }

    private fun reconcileInfo(): WorkInfo = workInfo(RECONCILE_WORK_NAME)

    private fun workInfo(name: String): WorkInfo = workManager.getWorkInfosForUniqueWork(name).get().single()

    class FormerWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
        override suspend fun doWork(): Result = Result.success()
    }
}
