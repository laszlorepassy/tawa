package hu.repassylaszlo.tawa.reminding

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.Data
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import hu.repassylaszlo.tawa.core.data.AppDatabase
import hu.repassylaszlo.tawa.core.data.entity.ReminderOccurrenceEntity
import hu.repassylaszlo.tawa.scheduling.AlarmScheduler
import hu.repassylaszlo.tawa.scheduling.FakeTimeProvider
import hu.repassylaszlo.tawa.scheduling.insertPractice
import hu.repassylaszlo.tawa.tracking.EntryWriter
import hu.repassylaszlo.tawa.tracking.testMalaLog
import io.mockk.mockk
import io.mockk.verify
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

private const val RESOLVE_DEADLINE_MS = 24 * 3600 * 1000L

@RunWith(AndroidJUnit4::class)
class AnswerWorkerTest {
    private lateinit var database: AppDatabase
    private lateinit var alarmScheduler: AlarmScheduler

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

    private fun buildWorker(occId: Long, status: String, now: Instant): AnswerWorker {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val notificationPoster = NotificationPoster(context)
        val entryWriter = EntryWriter(
            database.entryDao(), database.reminderOccurrenceDao(),
            alarmScheduler, notificationPoster, FakeTimeProvider(now),
            testMalaLog(context, database, FakeTimeProvider(now)),
        )
        val responder = AnswerResponder(entryWriter)
        val inputData = Data.Builder()
            .putLong(AnswerWorker.KEY_OCCURRENCE_ID, occId)
            .putString(AnswerWorker.KEY_STATUS, status)
            .build()
        val factory = object : WorkerFactory() {
            override fun createWorker(appContext: Context, workerClassName: String, workerParameters: WorkerParameters) =
                AnswerWorker(appContext, workerParameters, responder)
        }
        return TestListenableWorkerBuilder<AnswerWorker>(context)
            .setInputData(inputData)
            .setWorkerFactory(factory)
            .build()
    }

    private suspend fun insertOccurrence(scheduledDate: String): Pair<Long, Long> {
        val practiceId = database.insertPractice()
        val scheduledAt = Instant.parse("${scheduledDate}T20:00:00Z").toEpochMilliseconds()
        val occId = database.reminderOccurrenceDao().upsert(
            ReminderOccurrenceEntity(
                practiceId = practiceId, scheduledDate = scheduledDate, scheduledAtEpochMs = scheduledAt,
                state = "ARMED", notifiedAtEpochMs = null,
                resolveDeadlineMs = scheduledAt + RESOLVE_DEADLINE_MS,
            ),
        )
        return practiceId to occId
    }

    @Test
    fun idempotentUpsertOnRedelivery() = runBlocking {
        val (practiceId, occId) = insertOccurrence("2026-09-01")
        buildWorker(occId, AnswerWorker.STATUS_COMPLETED, Instant.parse("2026-09-01T20:05:00Z")).doWork()
        buildWorker(occId, AnswerWorker.STATUS_COMPLETED, Instant.parse("2026-09-01T20:05:30Z")).doWork()

        val entries = database.entryDao().findByPracticeAndDate(practiceId, "2026-09-01")
        assertEquals(1, entries.size)
        assertEquals("COMPLETED", entries.single().status)
        assertEquals("RESOLVED", database.reminderOccurrenceDao().findById(occId)?.state)
        verify(exactly = 2) { alarmScheduler.cancel(occId) }
    }

    @Test
    fun answerGivenAfterMidnightCreditsTheOriginDate() = runBlocking {
        val (practiceId, occId) = insertOccurrence("2026-09-01")
        buildWorker(occId, AnswerWorker.STATUS_COMPLETED, Instant.parse("2026-09-02T00:40:00Z")).doWork()

        assertEquals("COMPLETED", database.entryDao().findByPracticeAndDate(practiceId, "2026-09-01").single().status)
        assertTrue(database.entryDao().findByPracticeAndDate(practiceId, "2026-09-02").isEmpty())
    }
}
