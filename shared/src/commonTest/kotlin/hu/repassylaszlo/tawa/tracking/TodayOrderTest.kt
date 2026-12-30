package hu.repassylaszlo.tawa.tracking

import hu.repassylaszlo.tawa.domain.model.DailyGoal
import hu.repassylaszlo.tawa.domain.model.DayStatus
import hu.repassylaszlo.tawa.domain.model.EntryStatus
import hu.repassylaszlo.tawa.domain.model.PracticeType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.toInstant

private val TODAY: LocalDate = LocalDate.parse("2026-09-06")
private val ZONE: TimeZone = TimeZone.UTC

private val NOW: Instant = instantAt(14, 42)

private fun instantAt(hour: Int, minute: Int): Instant =
    TODAY.atTime(hour, minute).toInstant(ZONE)

private fun slot(
    minuteOfDay: Int? = null,
    status: EntryStatus = EntryStatus.UNKNOWN,
    slotId: Long? = 1L,
) = TodaySlot(slotId, minuteOfDay, status, occurrenceId = null)

private fun row(id: Long, vararg slots: TodaySlot) =
    TodayPracticeRow(
        practiceId = id,
        practiceName = "Practice$id",
        dayStatus = DayStatus.PENDING,
        colorArgb = 0,
        slots = slots.toList(),
    )

class TodayOrderTest {
    private val eight = 8 * 60
    private val nine = 9 * 60
    private val evening = 21 * 60

    private fun order(vararg rows: TodayPracticeRow) =
        orderTodayRows(rows.toList(), TODAY, ZONE, NOW).map { it.practiceId }

    @Test
    fun `what waits comes first, then what is later today, and last what is answered`() {
        val done = row(1, slot(eight, EntryStatus.COMPLETED))
        val missed = row(2, slot(nine, EntryStatus.MISSED))
        val later = row(3, slot(evening))
        val overdue = row(4, slot(eight))

        assertEquals(listOf(4L, 3L, 1L, 2L), order(done, missed, later, overdue))
    }

    @Test
    fun `more wanted than there are times keeps a practice among the waiting ones`() {
        val more = row(1, slot(eight, EntryStatus.COMPLETED))
            .copy(goal = DailyGoal(target = 2, type = PracticeType.UNTIMED))

        assertEquals(listOf(1L, 2L), order(row(2, slot(evening)), more))
    }

    @Test
    fun `what waits without a time is above what has one`() {
        assertEquals(listOf(2L, 1L), order(row(1, slot(eight)), row(2, slot(null))))
    }

    @Test
    fun `what is later is ordered by its nearest time`() {
        assertEquals(listOf(2L, 1L), order(row(1, slot(23 * 60)), row(2, slot(evening))))
    }

    @Test
    fun `a practice with several times waits if any of them has passed without an answer`() {
        val later = row(1, slot(20 * 60))
        val waiting = row(2, slot(eight, slotId = 1), slot(evening, slotId = 2))
        val answered = row(3, slot(eight, EntryStatus.COMPLETED, slotId = 1), slot(evening, slotId = 2))

        assertEquals(listOf(2L, 1L, 3L), order(answered, later, waiting))
    }

    @Test
    fun `nothing stays nothing`() = assertEquals(emptyList(), order())
}
