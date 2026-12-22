package hu.repassylaszlo.tawa.scheduling

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import hu.repassylaszlo.tawa.core.data.AppDatabase
import hu.repassylaszlo.tawa.core.data.entity.EntryEntity
import hu.repassylaszlo.tawa.core.data.entity.PracticeEntity
import hu.repassylaszlo.tawa.core.data.entity.ReminderOccurrenceEntity
import io.mockk.mockk
import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

private const val RECONCILE_PERIOD_HOURS = 1L
private const val RESOLVE_DEADLINE_HOURS = 24L

@RunWith(AndroidJUnit4::class)
class MidnightSweepWorkerTest {
    private lateinit var database: AppDatabase
    private val now: Instant = Instant.parse("2026-09-02T00:05:00Z")
    private val yesterday = "2026-09-01"

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        WorkManagerTestInitHelper.initializeTestWorkManager(
            context,
            Configuration.Builder().setExecutor(SynchronousExecutor()).build(),
        )
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
    }

    @After
    fun tearDown() = database.close()

    private fun buildWorker(): MidnightSweepWorker {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val daos = SchedulingDaos(
            database.practiceDao(), database.reminderSlotDao(), database.reminderOccurrenceDao(),
        )
        val resolver = OccurrenceResolver(
            daos, mockk(relaxed = true), RESOLVE_DEADLINE_HOURS,
        )
        val workScheduler = WorkScheduler(context, FakeTimeProvider(now), RECONCILE_PERIOD_HOURS)
        val factory = object : WorkerFactory() {
            override fun createWorker(appContext: Context, workerClassName: String, workerParameters: WorkerParameters) =
                MidnightSweepWorker(appContext, workerParameters, resolver, FakeTimeProvider(now), workScheduler)
        }
        return TestListenableWorkerBuilder<MidnightSweepWorker>(context).setWorkerFactory(factory).build()
    }

    private suspend fun insertPractice(): Long {
        val practiceId = database.practiceDao().insert(
            PracticeEntity(name = "Read", colorArgb = 0, notes = null, archivedAt = null, createdAt = now.toString()),
        )
        return practiceId
    }

    private fun occurrence(practiceId: Long, state: String) = ReminderOccurrenceEntity(
        practiceId = practiceId,
        scheduledDate = yesterday,
        scheduledAtEpochMs = Instant.parse("2026-09-01T20:00:00Z").toEpochMilli(),
        state = state,
        notifiedAtEpochMs = null,
        resolveDeadlineMs = Instant.parse("2026-09-02T20:00:00Z").toEpochMilli(),
    )

    @Test
    fun closesAnUnansweredOccurrenceWithoutRecordingAnything() = runBlocking {
        val practiceId = insertPractice()
        val occId = database.reminderOccurrenceDao().upsert(occurrence(practiceId, "ARMED"))

        buildWorker().doWork()

        assertTrue(database.entryDao().findByPracticeAndDate(practiceId, yesterday).isEmpty())
        assertEquals("RESOLVED", database.reminderOccurrenceDao().findById(occId)?.state)
    }

    /** A stale `ARMED` occurrence beside an answered entry must not touch the answer. */
    @Test
    fun aCompletedEntryIsNeverOverwrittenByTheSweep() = runBlocking {
        val practiceId = insertPractice()
        database.entryDao().insert(
            EntryEntity(
                practiceId = practiceId, date = yesterday, slotId = 0, status = "COMPLETED", value = null,
                answeredAt = "${yesterday}T09:00:00Z", source = "IN_APP",
            ),
        )
        val occId = database.reminderOccurrenceDao().upsert(occurrence(practiceId, "ARMED"))

        buildWorker().doWork()

        val entry = database.entryDao().findByPracticeAndDate(practiceId, yesterday).single()
        assertEquals("COMPLETED", entry.status)
        assertEquals("IN_APP", entry.source)
        assertEquals("RESOLVED", database.reminderOccurrenceDao().findById(occId)?.state)
    }
}
