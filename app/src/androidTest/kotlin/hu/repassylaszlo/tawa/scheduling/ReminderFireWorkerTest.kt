package hu.repassylaszlo.tawa.scheduling

import android.content.Context
import androidx.room3.Room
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
import hu.repassylaszlo.tawa.core.data.daos
import hu.repassylaszlo.tawa.core.data.entity.EntryEntity
import hu.repassylaszlo.tawa.core.data.entity.ReminderOccurrenceEntity
import hu.repassylaszlo.tawa.reminding.NotificationPoster
import hu.repassylaszlo.tawa.reminding.SittingDisk
import hu.repassylaszlo.tawa.reminding.SittingStore
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReminderFireWorkerTest {
    private lateinit var database: AppDatabase
    private lateinit var notificationPoster: NotificationPoster

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        WorkManagerTestInitHelper.initializeTestWorkManager(
            context,
            Configuration.Builder().setExecutor(SynchronousExecutor()).build(),
        )
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        notificationPoster = mockk(relaxed = true)
    }

    @After
    fun tearDown() = database.close()

    /** Nothing is running. */
    private val sittings = SittingStore(
        object : SittingDisk {
            override val boot = 1

            override fun read(key: String): String? = null

            override fun write(key: String, value: String?) = Unit
        },
    )

    private fun buildWorker(occId: Long, now: Instant): ReminderFireWorker {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val daos = database.daos()
        val handler = ReminderFireHandler(daos, notificationPoster, FakeTimeProvider(now), sittings)
        val inputData = Data.Builder().putLong(ReminderFireWorker.KEY_OCCURRENCE_ID, occId).build()
        val factory = object : WorkerFactory() {
            override fun createWorker(appContext: Context, workerClassName: String, workerParameters: WorkerParameters) =
                ReminderFireWorker(appContext, workerParameters, handler)
        }
        return TestListenableWorkerBuilder<ReminderFireWorker>(context)
            .setInputData(inputData)
            .setWorkerFactory(factory)
            .build()
    }

    private suspend fun insertPractice(): Long =
        database.insertPractice(name = "Exercise")

    private suspend fun insertArmedOccurrence(
        practiceId: Long,
        scheduledDate: String,
        scheduledAt: Instant,
        slotId: Long = 0,
    ): Long =
        database.reminderOccurrenceDao().upsert(
            ReminderOccurrenceEntity(
                practiceId = practiceId, slotId = slotId, scheduledDate = scheduledDate,
                scheduledAtEpochMs = scheduledAt.toEpochMilliseconds(),
                state = "ARMED", notifiedAtEpochMs = null,
                resolveDeadlineMs = scheduledAt.toEpochMilliseconds() + 24 * 3600 * 1000L,
            ),
        )

    @Test
    fun postsTheNotificationAndRecordsFiredState() = runBlocking {
        coEvery { notificationPoster.postReminder(any(), any(), any()) } returns true
        val practiceId = insertPractice()
        val now = Instant.parse("2026-09-01T08:00:00Z")
        val occId = insertArmedOccurrence(practiceId, "2026-09-01", now)
        buildWorker(occId, now).doWork()

        coVerify { notificationPoster.postReminder(occId, "Exercise") }
        val stored = database.reminderOccurrenceDao().findById(occId)
        assertEquals("FIRED", stored?.state)
        assertEquals(now.toEpochMilliseconds(), stored?.notifiedAtEpochMs)
    }

    @Test
    fun aGatedPostRecordsNoNotifiedAtAndStillLandsOnFired() = runBlocking {
        coEvery { notificationPoster.postReminder(any(), any(), any()) } returns false
        val practiceId = insertPractice()
        val now = Instant.parse("2026-09-01T08:00:00Z")
        val occId = insertArmedOccurrence(practiceId, "2026-09-01", now)
        buildWorker(occId, now).doWork()

        val stored = database.reminderOccurrenceDao().findById(occId)
        assertEquals("FIRED", stored?.state)
        assertNull("a suppressed post must not record a notification", stored?.notifiedAtEpochMs)
        assertTrue(database.entryDao().findByPracticeId(practiceId).isEmpty())
    }

    @Test
    fun anAlreadyCompletedSlotSuppressesTheNotificationAndLandsOnATerminalState() = runBlocking {
        val practiceId = insertPractice()
        database.entryDao().insert(completedEntry(practiceId, "2026-09-01"))
        val now = Instant.parse("2026-09-01T08:00:00Z")
        val occId = insertArmedOccurrence(practiceId, "2026-09-01", now)
        buildWorker(occId, now).doWork()

        coVerify(exactly = 0) { notificationPoster.postReminder(any(), any(), any()) }
        assertEquals("SUPPRESSED", database.reminderOccurrenceDao().findById(occId)?.state)
        assertTrue(
            "a suppressed-by-answer occurrence must be invisible to the midnight sweep",
            database.reminderOccurrenceDao().findUnresolved().none { it.id == occId },
        )
    }

    @Test
    fun anAlreadySkippedSlotAlsoSuppressesTheNotification() = runBlocking {
        val practiceId = insertPractice()
        database.entryDao().insert(completedEntry(practiceId, "2026-09-01").copy(status = "SKIPPED"))
        val now = Instant.parse("2026-09-01T08:00:00Z")
        val occId = insertArmedOccurrence(practiceId, "2026-09-01", now)
        buildWorker(occId, now).doWork()

        coVerify(exactly = 0) { notificationPoster.postReminder(any(), any(), any()) }
        assertEquals("SUPPRESSED", database.reminderOccurrenceDao().findById(occId)?.state)
    }

    /** `MISSED` still waits for an answer. */
    @Test
    fun aMissedEntryStillFires() = runBlocking {
        coEvery { notificationPoster.postReminder(any(), any(), any()) } returns true
        val practiceId = insertPractice()
        database.entryDao().insert(completedEntry(practiceId, "2026-09-01").copy(status = "MISSED"))
        val now = Instant.parse("2026-09-01T08:00:00Z")
        val occId = insertArmedOccurrence(practiceId, "2026-09-01", now)
        buildWorker(occId, now).doWork()

        coVerify { notificationPoster.postReminder(occId, "Exercise") }
        assertEquals("FIRED", database.reminderOccurrenceDao().findById(occId)?.state)
    }

    /** An answer given before there was any reminder time has `slotId = 0`. */
    @Test
    fun anAnswerUnderTheSlotSentinelSuppressesADifferentlyIdentifiedSlot() = runBlocking {
        val practiceId = insertPractice()
        database.entryDao().insert(completedEntry(practiceId, "2026-09-01"))
        val now = Instant.parse("2026-09-01T08:00:00Z")
        val occId = insertArmedOccurrence(practiceId, "2026-09-01", now, slotId = 42)
        buildWorker(occId, now).doWork()

        coVerify(exactly = 0) { notificationPoster.postReminder(any(), any(), any()) }
        assertEquals("SUPPRESSED", database.reminderOccurrenceDao().findById(occId)?.state)
    }

    private fun completedEntry(practiceId: Long, date: String) = EntryEntity(
        practiceId = practiceId, date = date, slotId = 0, status = "COMPLETED", value = null,
        answeredAt = "${date}T08:00:00Z", source = "NOTIFICATION",
    )
}
