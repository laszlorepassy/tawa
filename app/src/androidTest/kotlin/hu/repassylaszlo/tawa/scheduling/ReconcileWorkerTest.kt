package hu.repassylaszlo.tawa.scheduling

import android.content.Context
import androidx.room3.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import hu.repassylaszlo.tawa.core.data.AppDatabase
import hu.repassylaszlo.tawa.core.data.daos
import hu.repassylaszlo.tawa.core.data.entity.EntryEntity
import hu.repassylaszlo.tawa.core.data.entity.PracticeEntity
import hu.repassylaszlo.tawa.core.data.entity.ReminderOccurrenceEntity
import hu.repassylaszlo.tawa.portability.AutoBackup
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

private const val HOUR_SECONDS = 3600L
private const val MINUTE_SECONDS = 60L
private const val RECONCILE_PERIOD_HOURS = 1L
private const val RESOLVE_DEADLINE_HOURS = 24L
private const val YESTERDAY = "2026-09-01"

@RunWith(AndroidJUnit4::class)
class ReconcileWorkerTest {
    private lateinit var database: AppDatabase
    private lateinit var alarmScheduler: AlarmScheduler
    private val autoBackup = mockk<AutoBackup>(relaxed = true)
    private val planner = mockk<OccurrencePlanner>(relaxed = true)
    private val now: Instant = Instant.parse("2026-09-02T01:00:00Z")

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        WorkManagerTestInitHelper.initializeTestWorkManager(
            context,
            Configuration.Builder().setExecutor(SynchronousExecutor()).build(),
        )
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        alarmScheduler = mockk(relaxed = true)
    }

    @After
    fun tearDown() = database.close()

    private fun buildWorker(): ReconcileWorker {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val daos = database.daos()
        val resolver = OccurrenceResolver(
            daos, alarmScheduler, RESOLVE_DEADLINE_HOURS,
        )
        val factory = object : WorkerFactory() {
            override fun createWorker(appContext: Context, workerClassName: String, workerParameters: WorkerParameters) =
                ReconcileWorker(
                    appContext, workerParameters, resolver, planner, FakeTimeProvider(now), autoBackup,
                    mockk(relaxed = true), mockk(relaxed = true),
                )
        }
        return TestListenableWorkerBuilder<ReconcileWorker>(context).setWorkerFactory(factory).build()
    }

    private suspend fun insertPractice(): Long {
        val practiceId = database.practiceDao().insert(
            PracticeEntity(name = "Read", colorArgb = 0, notes = null, archivedAt = null, createdAt = now.toString()),
        )
        return practiceId
    }

    @Test
    fun theWeeklyBackupIsMadeHereWhenItIsDue() = runBlocking {
        buildWorker().doWork()

        coVerify(exactly = 1) { autoBackup.saveIfDue() }
    }

    @Test
    fun theComingDaysArePlannedWithoutTheAppBeingOpened() = runBlocking {
        buildWorker().doWork()

        coVerify(exactly = 1) { planner.replanAll() }
    }

    @Test
    fun aDroppedAlarmIsFiredLateInsteadOfLost() = runBlocking {
        val practiceId = insertPractice()
        val occId = database.reminderOccurrenceDao().upsert(
            occurrence(practiceId, "2026-09-02", now.minus((30 * MINUTE_SECONDS).seconds).toEpochMilliseconds(), "ARMED"),
        )

        buildWorker().doWork()

        verify { alarmScheduler.schedule(occId, now.toEpochMilliseconds()) }
        assertTrue(database.entryDao().findByPracticeId(practiceId).isEmpty())
        assertEquals("ARMED", database.reminderOccurrenceDao().findById(occId)?.state)
    }

    @Test
    fun aFutureArmedOccurrenceIsReArmedAtItsOriginalInstant() = runBlocking {
        val practiceId = insertPractice()
        val scheduledAt = now.plus((3 * HOUR_SECONDS).seconds)
        every { alarmScheduler.schedule(any(), any()) } returns false
        val occId = database.reminderOccurrenceDao().upsert(
            occurrence(practiceId, "2026-09-02", scheduledAt.toEpochMilliseconds(), "ARMED"),
        )

        buildWorker().doWork()

        verify { alarmScheduler.schedule(occId, scheduledAt.toEpochMilliseconds()) }
        verify(exactly = 0) { alarmScheduler.cancel(any()) }
        val stored = database.reminderOccurrenceDao().findById(occId)
        assertEquals("ARMED", stored?.state)
        assertEquals(false, stored?.exact)
        assertTrue(database.entryDao().findByPracticeId(practiceId).isEmpty())
    }

    /** It already reached the user: arming it again would post the same reminder twice. */
    @Test
    fun aFiredOccurrenceAwaitingAnAnswerIsNotReArmed() = runBlocking {
        val practiceId = insertPractice()
        val occ = occurrence(practiceId, "2026-09-02", now.minus((30 * MINUTE_SECONDS).seconds).toEpochMilliseconds(), "FIRED")
            .copy(notifiedAtEpochMs = now.minus((30 * MINUTE_SECONDS).seconds).toEpochMilliseconds())
        val occId = database.reminderOccurrenceDao().upsert(occ)

        buildWorker().doWork()

        verify(exactly = 0) { alarmScheduler.schedule(any(), any()) }
        verify(exactly = 0) { alarmScheduler.cancel(any()) }
        assertEquals("FIRED", database.reminderOccurrenceDao().findById(occId)?.state)
        assertTrue(database.entryDao().findByPracticeId(practiceId).isEmpty())
    }

    @Test
    fun hardResolveDeadlineForceResolvesRegardlessOfState() = runBlocking {
        val practiceId = insertPractice()
        val occId = database.reminderOccurrenceDao().upsert(
            occurrence(practiceId, "2026-08-31", now.minus((25 * HOUR_SECONDS).seconds).toEpochMilliseconds(), "ARMED"),
        )

        buildWorker().doWork()

        verify { alarmScheduler.cancel(occId) }
        verify(exactly = 0) { alarmScheduler.schedule(any(), any()) }
        assertTrue(database.entryDao().findByPracticeAndDate(practiceId, "2026-08-31").isEmpty())
        assertEquals("ABANDONED", database.reminderOccurrenceDao().findById(occId)?.state)
    }

    @Test
    fun anUnansweredReminderOfYesterdayIsClosedWithoutRecordingAnything() = runBlocking {
        val practiceId = insertPractice()
        val occId = database.reminderOccurrenceDao().upsert(yesterdayEvening(practiceId))

        buildWorker().doWork()

        assertTrue(database.entryDao().findByPracticeAndDate(practiceId, YESTERDAY).isEmpty())
        assertEquals("RESOLVED", database.reminderOccurrenceDao().findById(occId)?.state)
    }

    /** A stale `ARMED` occurrence beside an answered entry must not touch the answer. */
    @Test
    fun anAnswerOfYesterdayIsNeverOverwritten() = runBlocking {
        val practiceId = insertPractice()
        database.entryDao().insert(
            EntryEntity(
                practiceId = practiceId, date = YESTERDAY, slotId = 0, status = "COMPLETED", value = null,
                answeredAt = "${YESTERDAY}T09:00:00Z", source = "IN_APP",
            ),
        )
        val occId = database.reminderOccurrenceDao().upsert(yesterdayEvening(practiceId))

        buildWorker().doWork()

        val entry = database.entryDao().findByPracticeAndDate(practiceId, YESTERDAY).single()
        assertEquals("COMPLETED", entry.status)
        assertEquals("IN_APP", entry.source)
        assertEquals("RESOLVED", database.reminderOccurrenceDao().findById(occId)?.state)
    }

    private fun yesterdayEvening(practiceId: Long) =
        occurrence(practiceId, YESTERDAY, Instant.parse("${YESTERDAY}T20:00:00Z").toEpochMilliseconds(), "ARMED")

    private fun occurrence(practiceId: Long, date: String, scheduledAtEpochMs: Long, state: String) = ReminderOccurrenceEntity(
        practiceId = practiceId,
        scheduledDate = date,
        scheduledAtEpochMs = scheduledAtEpochMs,
        state = state,
        notifiedAtEpochMs = null,
        resolveDeadlineMs = scheduledAtEpochMs + RESOLVE_DEADLINE_HOURS * HOUR_SECONDS * 1000,
    )
}
