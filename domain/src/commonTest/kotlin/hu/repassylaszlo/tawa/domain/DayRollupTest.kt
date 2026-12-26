package hu.repassylaszlo.tawa.domain

import hu.repassylaszlo.tawa.domain.model.DailyGoal
import hu.repassylaszlo.tawa.domain.model.DayStatus
import hu.repassylaszlo.tawa.domain.model.Entry
import hu.repassylaszlo.tawa.domain.model.EntryStatus
import hu.repassylaszlo.tawa.domain.model.ReminderSlot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.datetime.LocalDate

class DayRollupTest {
    private val date = LocalDate(2026, 9, 1)
    private val slots = listOf(
        ReminderSlot(id = 1, practiceId = 1, minuteOfDay = 480, enabled = true),
        ReminderSlot(id = 2, practiceId = 1, minuteOfDay = 840, enabled = true),
        ReminderSlot(id = 3, practiceId = 1, minuteOfDay = 1200, enabled = true),
    )

    private val everySlot = DailyGoal(target = slots.size)

    private fun entry(slotId: Long, status: EntryStatus) =
        Entry(practiceId = 1, date = date, slotId = slotId, status = status)

    @Test
    fun `a 3-slot day with 2 completed and 1 unknown reports partial completion`() {
        val entries = listOf(
            entry(1, EntryStatus.COMPLETED),
            entry(2, EntryStatus.COMPLETED),
            entry(3, EntryStatus.UNKNOWN),
        )
        assertEquals(DayStatus.PARTIAL, rollupDay(date, everySlot, entries))
    }

    @Test
    fun `a sitting stopped early leaves the day as it was`() {
        val stopped = entry(-1, EntryStatus.SKIPPED).copy(minutes = 3)
        assertEquals(DayStatus.PENDING, rollupDay(date, everySlot, listOf(stopped)))
        assertEquals(DayStatus.PARTIAL, rollupDay(date, everySlot, listOf(stopped, entry(1, EntryStatus.COMPLETED))))
    }

    @Test
    fun `all slots completed rolls up to ALL_COMPLETED`() {
        val entries = slots.map { entry(it.id, EntryStatus.COMPLETED) }
        assertEquals(DayStatus.ALL_COMPLETED, rollupDay(date, everySlot, entries))
    }

    @Test
    fun `a missed slot alongside a completed one rolls up to PARTIAL`() {
        val entries = listOf(
            entry(1, EntryStatus.COMPLETED),
            entry(2, EntryStatus.MISSED),
            entry(3, EntryStatus.COMPLETED),
        )
        assertEquals(DayStatus.PARTIAL, rollupDay(date, everySlot, entries))
    }

    @Test
    fun `a day answered only with no is still open, not a failure`() {
        val entries = slots.map { entry(it.id, EntryStatus.MISSED) }
        assertEquals(DayStatus.PENDING, rollupDay(date, everySlot, entries))
    }

    @Test
    fun `a no alongside only unknown and skipped slots is still open`() {
        val entries = listOf(
            entry(1, EntryStatus.MISSED),
            entry(2, EntryStatus.SKIPPED),
            entry(3, EntryStatus.UNKNOWN),
        )
        assertEquals(DayStatus.PENDING, rollupDay(date, everySlot, entries))
    }

    @Test
    fun `a met goal completes the day although a reminder time went unanswered`() {
        val entries = listOf(entry(1, EntryStatus.COMPLETED), entry(3, EntryStatus.COMPLETED))
        assertEquals(DayStatus.ALL_COMPLETED, rollupDay(date, DailyGoal(target = 2), entries))
    }

    @Test
    fun `all slots skipped rolls up to ALL_SKIPPED`() {
        val entries = slots.map { entry(it.id, EntryStatus.SKIPPED) }
        assertEquals(DayStatus.ALL_SKIPPED, rollupDay(date, everySlot, entries))
    }

    @Test
    fun `no entries at all rolls up to PENDING`() {
        assertEquals(DayStatus.PENDING, rollupDay(date, everySlot, emptyList()))
    }

    @Test
    fun `a practice without reminder times and without an entry rolls up to PENDING`() {
        assertEquals(DayStatus.PENDING, rollupDay(date, DailyGoal(), emptyList()))
    }
}
