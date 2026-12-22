package hu.repassylaszlo.tawa.tracking

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import hu.repassylaszlo.tawa.core.data.entity.ReminderOccurrenceEntity
import hu.repassylaszlo.tawa.domain.model.EntryStatus
import hu.repassylaszlo.tawa.practice.PracticeRepositoryTestFixture
import hu.repassylaszlo.tawa.scheduling.AlarmScheduler
import hu.repassylaszlo.tawa.scheduling.OccurrenceResolver
import hu.repassylaszlo.tawa.scheduling.SchedulingDaos
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

private const val MORNING_MINUTE = 8 * 60
private const val RESOLVE_DEADLINE_HOURS = 24L
private const val RESOLVE_DEADLINE_MS = RESOLVE_DEADLINE_HOURS * 3600 * 1000L
private const val STATE_ARMED = "ARMED"
private const val STATE_FIRED = "FIRED"
private const val STATE_RESOLVED = "RESOLVED"

/** A cleared answer stays open today and becomes missed after midnight, by the real [OccurrenceResolver]. */
@RunWith(AndroidJUnit4::class)
class ClearAnswerSweepTest {
    private lateinit var fixture: PracticeRepositoryTestFixture
    private lateinit var entryWriter: EntryWriter

    @Before
    fun setUp() {
        fixture = PracticeRepositoryTestFixture(ApplicationProvider.getApplicationContext<Context>())
        entryWriter = fixture.entryWriter()
    }

    @After
    fun tearDown() = fixture.close()

    private fun resolver(alarmScheduler: AlarmScheduler = mockk(relaxed = true)): OccurrenceResolver {
        val daos = SchedulingDaos(
            fixture.database.practiceDao(),
            fixture.database.reminderSlotDao(),
            fixture.database.reminderOccurrenceDao(),
        )
        return OccurrenceResolver(
            daos, alarmScheduler, RESOLVE_DEADLINE_HOURS,
        )
    }

    private suspend fun armTodayOccurrence(): Triple<Long, Long, Long> {
        val seeded = fixture.seedPracticeWithEnabledSlot(name = "Meditate", minuteOfDay = MORNING_MINUTE)
        val today = fixture.timeProvider.today()
        val scheduledAt = today.atStartOfDay(fixture.timeProvider.zone())
            .plusMinutes(MORNING_MINUTE.toLong()).toInstant()
        val occId = fixture.database.reminderOccurrenceDao().upsert(
            ReminderOccurrenceEntity(
                practiceId = seeded.practiceId,
                slotId = seeded.slotId,
                scheduledDate = today.toString(),
                scheduledAtEpochMs = scheduledAt.toEpochMilli(),
                state = STATE_ARMED,
                notifiedAtEpochMs = null,
                resolveDeadlineMs = scheduledAt.toEpochMilli() + RESOLVE_DEADLINE_MS,
            ),
        )
        return Triple(seeded.practiceId, seeded.slotId, occId)
    }

    @Test
    fun aClearedSlotIsFoundAndClosedByTheFollowingMidnightSweep(): Unit = runBlocking {
        val (practiceId, slotId, occId) = armTodayOccurrence()
        val today = fixture.timeProvider.today()

        entryWriter.answerInApp(practiceId, today, slotId, InAppEntryStatus.COMPLETED, occId)
        assertEquals(1, fixture.database.entryDao().findByPracticeAndDate(practiceId, today.toString()).size)
        assertEquals(STATE_RESOLVED, fixture.database.reminderOccurrenceDao().findById(occId)?.state)

        entryWriter.clearAnswer(practiceId, today, slotId, occId)

        assertTrue(
            "clearing must delete the entry row, never write a sentinel status",
            fixture.database.entryDao().findByPracticeAndDate(practiceId, today.toString()).isEmpty(),
        )
        assertEquals(STATE_FIRED, fixture.database.reminderOccurrenceDao().findById(occId)?.state)

        val tomorrow = today.plusDays(1)
        resolver().sweepMidnight(tomorrow)

        assertTrue(
            "an unanswered slot leaves no entry behind at day's end",
            fixture.database.entryDao().findByPracticeAndDate(practiceId, today.toString()).isEmpty(),
        )
        assertEquals(STATE_RESOLVED, fixture.database.reminderOccurrenceDao().findById(occId)?.state)
    }

    @Test
    fun aClearedSlotIsNeitherReArmedNorForceResolvedBeforeMidnight(): Unit = runBlocking {
        val (practiceId, slotId, occId) = armTodayOccurrence()
        val today = fixture.timeProvider.today()
        entryWriter.answerInApp(practiceId, today, slotId, InAppEntryStatus.COMPLETED, occId)
        entryWriter.clearAnswer(practiceId, today, slotId, occId)

        // The hourly pass on the same day.
        val alarmScheduler = mockk<AlarmScheduler>(relaxed = true)
        val laterToday = fixture.timeProvider.now().plusSeconds(3600)
        resolver(alarmScheduler).reconcile(laterToday)

        verify(exactly = 0) { alarmScheduler.schedule(any(), any()) }
        verify(exactly = 0) { alarmScheduler.cancel(any()) }
        assertEquals(
            "reconcile must leave a same-day cleared occurrence exactly as clearAnswer left it",
            STATE_FIRED,
            fixture.database.reminderOccurrenceDao().findById(occId)?.state,
        )
        assertTrue(
            "reconcile must not resurrect the cleared entry",
            fixture.database.entryDao().findByPracticeAndDate(practiceId, today.toString()).isEmpty(),
        )
    }

    @Test
    fun reAnsweringAfterClearingWritesTheNewAnswerNormally(): Unit = runBlocking {
        val (practiceId, slotId, occId) = armTodayOccurrence()
        val today = fixture.timeProvider.today()
        entryWriter.answerInApp(practiceId, today, slotId, InAppEntryStatus.MISSED, occId)
        entryWriter.clearAnswer(practiceId, today, slotId, occId)

        entryWriter.answerInApp(practiceId, today, slotId, InAppEntryStatus.COMPLETED, occId)

        val entry = fixture.database.entryDao().findByPracticeAndDate(practiceId, today.toString()).single()
        assertEquals(EntryStatus.COMPLETED.name, entry.status)
        assertEquals(STATE_RESOLVED, fixture.database.reminderOccurrenceDao().findById(occId)?.state)
    }
}
