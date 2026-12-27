package hu.repassylaszlo.tawa.scheduling

import hu.repassylaszlo.tawa.core.data.Daos
import hu.repassylaszlo.tawa.core.data.dao.EntryDao
import hu.repassylaszlo.tawa.core.data.dao.PracticeDao
import hu.repassylaszlo.tawa.core.data.dao.ReminderOccurrenceDao
import hu.repassylaszlo.tawa.core.data.dao.ReminderSlotDao
import hu.repassylaszlo.tawa.core.data.entity.EntryEntity
import hu.repassylaszlo.tawa.core.data.entity.PracticeEntity
import hu.repassylaszlo.tawa.core.data.entity.ReminderOccurrenceEntity
import hu.repassylaszlo.tawa.core.data.entity.ReminderSlotEntity
import hu.repassylaszlo.tawa.core.time.TimeProvider
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

private const val PRACTICE_ID = 1L
private const val SLOT_ID = 10L
private const val RESOLVE_DEADLINE_HOURS = 24L
private val TODAY = LocalDate(2026, 1, 1)
private val EIGHT = Instant.parse("${TODAY}T08:00:00Z").toEpochMilliseconds()

class OccurrencePlannerTest {
    private val practiceDao = mockk<PracticeDao>()
    private val reminderSlotDao = mockk<ReminderSlotDao>()
    private val reminderOccurrenceDao = mockk<ReminderOccurrenceDao>()
    private val entryDao = mockk<EntryDao>()
    private val alarmScheduler = mockk<AlarmScheduler>()
    private val timeProvider = mockk<TimeProvider>()
    private val planner = OccurrencePlanner(
        Daos(practiceDao, reminderSlotDao, entryDao, reminderOccurrenceDao),
        alarmScheduler, timeProvider,
        resolveDeadlineHours = RESOLVE_DEADLINE_HOURS,
    )

    private fun stubTimeAndDefaults() {
        every { timeProvider.today() } returns TODAY
        every { timeProvider.zone() } returns TimeZone.UTC
        setTime("07:00")
        every { alarmScheduler.cancel(any()) } returns Unit
        coEvery { reminderOccurrenceDao.findByPracticeSlotDate(any(), any(), any()) } returns null
        coEvery { reminderOccurrenceDao.upsert(any()) } returns 100L
        coEvery { reminderOccurrenceDao.updateExact(any(), any()) } returns Unit
        coEvery { entryDao.findByPracticeAndDate(any(), any()) } returns emptyList()
        every { alarmScheduler.schedule(any(), any()) } returns true
    }

    private fun setTime(time: String) {
        every { timeProvider.now() } returns Instant.parse("${TODAY}T$time:00Z")
    }

    /** What is written for today's 08:00 over [existing] when the plan is made at [time]. */
    private fun replannedToday(existing: ReminderOccurrenceEntity?, time: String): ReminderOccurrenceEntity? =
        runBlocking {
            stubTimeAndDefaults()
            setTime(time)
            coEvery { practiceDao.findAllSnapshot() } returns listOf(practice())
            coEvery { reminderSlotDao.findByPracticeId(PRACTICE_ID) } returns listOf(slot())
            coEvery { reminderOccurrenceDao.findByPracticeId(PRACTICE_ID) } returns listOfNotNull(existing)
            coEvery { reminderOccurrenceDao.findByPracticeSlotDate(any(), any(), TODAY.toString()) } returns existing
            val written = mutableListOf<ReminderOccurrenceEntity>()
            coEvery { reminderOccurrenceDao.upsert(capture(written)) } returns 100L

            planner.replanAll()

            written.singleOrNull { it.scheduledDate == TODAY.toString() }
        }

    @Test
    fun `a time already past when it is set waits for an answer without ringing`() {
        assertEquals("FIRED", replannedToday(existing = null, time = "09:00")?.state)
        verify(exactly = 0) { alarmScheduler.schedule(any(), EIGHT) }
    }

    @Test
    fun `an armed reminder that is late keeps its alarm`() {
        val late = occurrence(5, TODAY.toString(), "ARMED").copy(scheduledAtEpochMs = EIGHT)

        assertEquals("ARMED", replannedToday(late, time = "08:05")?.state)
        verify { alarmScheduler.schedule(any(), EIGHT) }
    }

    @Test
    fun `a reminder that rang rings again only when it is moved to later in the day`() {
        val rang = occurrence(5, TODAY.toString(), "FIRED").copy(scheduledAtEpochMs = EIGHT - 3_600_000)

        assertEquals("ARMED", replannedToday(rang, time = "07:30")?.state)
        assertEquals(null, replannedToday(rang, time = "09:00"))
        assertEquals(null, replannedToday(rang.copy(scheduledAtEpochMs = EIGHT), time = "07:30"))
    }

    private fun practice(archived: Boolean = false) = PracticeEntity(
        id = PRACTICE_ID,
        name = "H",
        colorArgb = 0,
        notes = null,
        archived = archived,
        archivedAt = null,
        createdAt = "2026-01-01T00:00:00Z",
    )

    private fun slot(id: Long = SLOT_ID, enabled: Boolean = true) =
        ReminderSlotEntity(id = id, practiceId = PRACTICE_ID, minuteOfDay = 480, enabled = enabled)

    private fun entry(status: String, date: String = TODAY.toString(), slotId: Long = SLOT_ID) = EntryEntity(
        practiceId = PRACTICE_ID, date = date, slotId = slotId, status = status, value = null,
        answeredAt = "${date}T08:00:00Z", source = "IN_APP",
    )

    private fun occurrence(id: Long, date: String, state: String) = ReminderOccurrenceEntity(
        id = id, practiceId = PRACTICE_ID, slotId = SLOT_ID, scheduledDate = date, scheduledAtEpochMs = 0,
        state = state, notifiedAtEpochMs = null, resolveDeadlineMs = 0,
    )

    @Test
    fun `a practice is planned for today and the next three days`() = runBlocking {
        stubTimeAndDefaults()
        coEvery { practiceDao.findAllSnapshot() } returns listOf(practice())
        coEvery { reminderSlotDao.findByPracticeId(PRACTICE_ID) } returns listOf(slot())
        coEvery { reminderOccurrenceDao.findByPracticeId(PRACTICE_ID) } returns emptyList()

        planner.replanAll()

        coVerify(exactly = 4) { reminderOccurrenceDao.upsert(any()) }
        coVerify(exactly = 4) { reminderOccurrenceDao.updateExact(100L, true) }
    }

    @Test
    fun `archived practice cancels every occurrence and is never planned`() = runBlocking {
        stubTimeAndDefaults()
        coEvery { practiceDao.findAllSnapshot() } returns listOf(practice(archived = true))
        coEvery { reminderOccurrenceDao.findByPracticeId(PRACTICE_ID) } returns
            listOf(occurrence(1, "2026-01-01", "ARMED"), occurrence(2, "2026-01-02", "ARMED"))
        every { alarmScheduler.cancel(any()) } returns Unit
        coEvery { reminderOccurrenceDao.deleteByPracticeId(PRACTICE_ID) } returns Unit

        planner.replanAll()

        coVerify(exactly = 0) { reminderSlotDao.findByPracticeId(any()) }
        coVerify(exactly = 0) { reminderOccurrenceDao.upsert(any()) }
        verify { alarmScheduler.cancel(1) }
        verify { alarmScheduler.cancel(2) }
        coVerify { reminderOccurrenceDao.deleteByPracticeId(PRACTICE_ID) }
    }

    @Test
    fun `practice with no enabled slots plans nothing`() = runBlocking {
        stubTimeAndDefaults()
        coEvery { practiceDao.findAllSnapshot() } returns listOf(practice())
        coEvery { reminderSlotDao.findByPracticeId(PRACTICE_ID) } returns listOf(slot(enabled = false))
        coEvery { reminderOccurrenceDao.findByPracticeId(PRACTICE_ID) } returns emptyList()

        planner.replanAll()

        coVerify(exactly = 0) { reminderOccurrenceDao.upsert(any()) }
    }

    @Test
    fun `an existing armed occurrence is updated in place, keeping the same id`() = runBlocking {
        stubTimeAndDefaults()
        coEvery { practiceDao.findAllSnapshot() } returns listOf(practice())
        coEvery { reminderSlotDao.findByPracticeId(PRACTICE_ID) } returns listOf(slot())
        coEvery { reminderOccurrenceDao.findByPracticeId(PRACTICE_ID) } returns emptyList()
        val existing = occurrence(id = 77, date = TODAY.toString(), state = "ARMED")
        coEvery {
            reminderOccurrenceDao.findByPracticeSlotDate(PRACTICE_ID, SLOT_ID, TODAY.toString())
        } returns existing
        coEvery { reminderOccurrenceDao.upsert(match { it.id == 77L }) } returns 77L

        planner.replanAll()

        coVerify { reminderOccurrenceDao.upsert(match { it.id == 77L }) }
    }

    @Test
    fun `an existing resolved occurrence for a due date is left untouched, never re-upserted`() = runBlocking {
        stubTimeAndDefaults()
        coEvery { practiceDao.findAllSnapshot() } returns listOf(practice())
        coEvery { reminderSlotDao.findByPracticeId(PRACTICE_ID) } returns listOf(slot())
        coEvery { reminderOccurrenceDao.findByPracticeId(PRACTICE_ID) } returns emptyList()
        val resolved = occurrence(id = 5, date = TODAY.toString(), state = "RESOLVED")
        coEvery {
            reminderOccurrenceDao.findByPracticeSlotDate(PRACTICE_ID, SLOT_ID, TODAY.toString())
        } returns resolved

        planner.replanAll()

        coVerify(exactly = 0) { reminderOccurrenceDao.upsert(match { it.scheduledDate == TODAY.toString() }) }
    }

    @Test
    fun `a deleted slot's armed occurrence is cancelled and deleted`() = runBlocking {
        stubTimeAndDefaults()
        coEvery { practiceDao.findAllSnapshot() } returns listOf(practice())
        coEvery { reminderSlotDao.findByPracticeId(PRACTICE_ID) } returns emptyList()
        val stale = occurrence(id = 9, date = TODAY.toString(), state = "ARMED")
        coEvery { reminderOccurrenceDao.findByPracticeId(PRACTICE_ID) } returns listOf(stale)
        every { alarmScheduler.cancel(9) } returns Unit
        coEvery { reminderOccurrenceDao.deleteById(9) } returns Unit

        planner.replanAll()

        verify { alarmScheduler.cancel(9) }
        coVerify { reminderOccurrenceDao.deleteById(9) }
        coVerify(exactly = 0) { reminderOccurrenceDao.upsert(any()) }
    }

    @Test
    fun `a completed entry for today arms nothing and schedules no alarm for that date`() = runBlocking {
        stubTimeAndDefaults()
        coEvery { practiceDao.findAllSnapshot() } returns listOf(practice())
        coEvery { reminderSlotDao.findByPracticeId(PRACTICE_ID) } returns listOf(slot())
        coEvery { reminderOccurrenceDao.findByPracticeId(PRACTICE_ID) } returns emptyList()
        coEvery { entryDao.findByPracticeAndDate(PRACTICE_ID, TODAY.toString()) } returns listOf(entry("COMPLETED"))

        planner.replanAll()

        coVerify(exactly = 0) { reminderOccurrenceDao.upsert(match { it.scheduledDate == TODAY.toString() }) }
        // The other three dates are still planned.
        coVerify(exactly = 3) { reminderOccurrenceDao.upsert(any()) }
    }

    @Test
    fun `a skipped entry for today also arms nothing for that date`() = runBlocking {
        stubTimeAndDefaults()
        coEvery { practiceDao.findAllSnapshot() } returns listOf(practice())
        coEvery { reminderSlotDao.findByPracticeId(PRACTICE_ID) } returns listOf(slot())
        coEvery { reminderOccurrenceDao.findByPracticeId(PRACTICE_ID) } returns emptyList()
        coEvery { entryDao.findByPracticeAndDate(PRACTICE_ID, TODAY.toString()) } returns listOf(entry("SKIPPED"))

        planner.replanAll()

        coVerify(exactly = 0) { reminderOccurrenceDao.upsert(match { it.scheduledDate == TODAY.toString() }) }
    }

    @Test
    fun `a missed entry for today still arms, keeping the correction route open`() = runBlocking {
        stubTimeAndDefaults()
        coEvery { practiceDao.findAllSnapshot() } returns listOf(practice())
        coEvery { reminderSlotDao.findByPracticeId(PRACTICE_ID) } returns listOf(slot())
        coEvery { reminderOccurrenceDao.findByPracticeId(PRACTICE_ID) } returns emptyList()
        coEvery { entryDao.findByPracticeAndDate(PRACTICE_ID, TODAY.toString()) } returns listOf(entry("MISSED"))

        planner.replanAll()

        coVerify(exactly = 4) { reminderOccurrenceDao.upsert(any()) }
    }

    @Test
    fun `an entry for another slot on the same date does not suppress this slot`() = runBlocking {
        stubTimeAndDefaults()
        coEvery { practiceDao.findAllSnapshot() } returns listOf(practice())
        coEvery { reminderSlotDao.findByPracticeId(PRACTICE_ID) } returns listOf(slot())
        coEvery { reminderOccurrenceDao.findByPracticeId(PRACTICE_ID) } returns emptyList()
        coEvery { entryDao.findByPracticeAndDate(PRACTICE_ID, TODAY.toString()) } returns
            listOf(entry("COMPLETED", slotId = SLOT_ID + 1))

        planner.replanAll()

        coVerify(exactly = 4) { reminderOccurrenceDao.upsert(any()) }
    }

    /** An answer given before there was any reminder time has `slotId = 0`. */
    @Test
    fun `an in-app answer stored under the slot sentinel suppresses a newly added reminder slot`() = runBlocking {
        stubTimeAndDefaults()
        coEvery { practiceDao.findAllSnapshot() } returns listOf(practice())
        coEvery { reminderSlotDao.findByPracticeId(PRACTICE_ID) } returns listOf(slot())
        coEvery { reminderOccurrenceDao.findByPracticeId(PRACTICE_ID) } returns emptyList()
        coEvery { entryDao.findByPracticeAndDate(PRACTICE_ID, TODAY.toString()) } returns
            listOf(entry("COMPLETED", slotId = 0L))

        planner.replanAll()

        coVerify(exactly = 0) { reminderOccurrenceDao.upsert(match { it.scheduledDate == TODAY.toString() }) }
    }

    @Test
    fun `an existing armed occurrence is still updated in place even when the entry is answered`() = runBlocking {
        stubTimeAndDefaults()
        coEvery { practiceDao.findAllSnapshot() } returns listOf(practice())
        coEvery { reminderSlotDao.findByPracticeId(PRACTICE_ID) } returns listOf(slot())
        coEvery { reminderOccurrenceDao.findByPracticeId(PRACTICE_ID) } returns emptyList()
        coEvery { entryDao.findByPracticeAndDate(PRACTICE_ID, TODAY.toString()) } returns listOf(entry("COMPLETED"))
        val existing = occurrence(id = 77, date = TODAY.toString(), state = "ARMED")
        coEvery {
            reminderOccurrenceDao.findByPracticeSlotDate(PRACTICE_ID, SLOT_ID, TODAY.toString())
        } returns existing
        coEvery { reminderOccurrenceDao.upsert(match { it.id == 77L }) } returns 77L

        planner.replanAll()

        coVerify { reminderOccurrenceDao.upsert(match { it.id == 77L }) }
    }

    /** `replanAll` runs on every resume: one query, not one per practice, time and date. */
    @Test
    fun `entries are read once per practice and date, not once per slot`() = runBlocking {
        stubTimeAndDefaults()
        coEvery { practiceDao.findAllSnapshot() } returns listOf(practice())
        coEvery { reminderSlotDao.findByPracticeId(PRACTICE_ID) } returns listOf(slot(), slot(id = SLOT_ID + 1))
        coEvery { reminderOccurrenceDao.findByPracticeId(PRACTICE_ID) } returns emptyList()

        planner.replanAll()

        coVerify(exactly = 4) { entryDao.findByPracticeAndDate(PRACTICE_ID, any()) }
        coVerify(exactly = 8) { reminderOccurrenceDao.upsert(any()) }
    }

    @Test
    fun `inexact scheduling result is persisted onto the occurrence row`() = runBlocking {
        stubTimeAndDefaults()
        every { alarmScheduler.schedule(any(), any()) } returns false
        coEvery { practiceDao.findAllSnapshot() } returns listOf(practice())
        coEvery { reminderSlotDao.findByPracticeId(PRACTICE_ID) } returns listOf(slot())
        coEvery { reminderOccurrenceDao.findByPracticeId(PRACTICE_ID) } returns emptyList()

        planner.replanAll()

        coVerify(atLeast = 1) { reminderOccurrenceDao.updateExact(100L, false) }
    }
}
