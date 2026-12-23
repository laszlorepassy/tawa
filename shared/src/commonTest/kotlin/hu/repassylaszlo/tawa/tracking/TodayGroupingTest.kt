package hu.repassylaszlo.tawa.tracking

import hu.repassylaszlo.tawa.domain.model.DayStatus
import hu.repassylaszlo.tawa.domain.model.EntryStatus
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals

private val TODAY: LocalDate = LocalDate.parse("2026-09-06")
private val ZONE: ZoneId = ZoneId.of("UTC")

private val NOW: Instant = instantAt(14, 42)

private fun instantAt(hour: Int, minute: Int): Instant =
    TODAY.atStartOfDay(ZONE).plusMinutes((hour * 60 + minute).toLong()).toInstant()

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

class TodayGroupingTest {
    @Test
    fun `an untimed unanswered slot sorts above a timed one within Now`() {
        val timed = row(1, slot(minuteOfDay = 8 * 60))
        val untimed = row(2, slot(minuteOfDay = null))

        val sections = groupTodayRows(listOf(timed, untimed), TODAY, ZONE, NOW)

        val nowSection = sections.single { it.kind == TodaySectionKind.NOW }
        assertEquals(listOf(2L, 1L), nowSection.rows.map { it.practiceId })
    }

    @Test
    fun `an overdue unanswered slot lands the practice in Now`() {
        val overdue = row(1, slot(minuteOfDay = 8 * 60))

        val sections = groupTodayRows(listOf(overdue), TODAY, ZONE, NOW)

        assertEquals(listOf(TodaySectionKind.NOW), sections.map { it.kind })
        assertEquals(listOf(1L), sections.single().rows.map { it.practiceId })
    }

    @Test
    fun `a future unanswered slot lands the practice in Later`() {
        val future = row(1, slot(minuteOfDay = 21 * 60))

        val sections = groupTodayRows(listOf(future), TODAY, ZONE, NOW)

        assertEquals(listOf(TodaySectionKind.LATER), sections.map { it.kind })
        assertEquals(listOf(1L), sections.single().rows.map { it.practiceId })
    }

    @Test
    fun `Later orders by nearest future time ascending`() {
        val at23 = row(1, slot(minuteOfDay = 23 * 60))
        val at21 = row(2, slot(minuteOfDay = 21 * 60))

        val sections = groupTodayRows(listOf(at23, at21), TODAY, ZONE, NOW)

        assertEquals(listOf(2L, 1L), sections.single().rows.map { it.practiceId })
    }

    @Test
    fun `a practice whose every slot is answered lands in Answered`() {
        val done = row(1, slot(minuteOfDay = 8 * 60, status = EntryStatus.COMPLETED))

        val sections = groupTodayRows(listOf(done), TODAY, ZONE, NOW)

        assertEquals(listOf(TodaySectionKind.DONE), sections.map { it.kind })
        assertEquals(listOf(1L), sections.single().rows.map { it.practiceId })
    }

    @Test
    fun `Answered treats a MISSED slot as answered, not pending`() {
        val missed = row(1, slot(minuteOfDay = 8 * 60, status = EntryStatus.MISSED))

        val sections = groupTodayRows(listOf(missed), TODAY, ZONE, NOW)

        assertEquals(listOf(TodaySectionKind.DONE), sections.map { it.kind })
    }

    @Test
    fun `a multi-slot practice with one overdue slot and one future slot lands in Now`() {
        val multiSlot = row(
            1,
            slot(slotId = 1L, minuteOfDay = 8 * 60),
            slot(slotId = 2L, minuteOfDay = 21 * 60),
        )

        val sections = groupTodayRows(listOf(multiSlot), TODAY, ZONE, NOW)

        assertEquals(listOf(TodaySectionKind.NOW), sections.map { it.kind })
        assertEquals(listOf(1L), sections.single().rows.map { it.practiceId })
    }

    @Test
    fun `a multi-slot practice with one answered slot and one future slot lands in Later`() {
        val multiSlot = row(
            1,
            slot(slotId = 1L, minuteOfDay = 8 * 60, status = EntryStatus.COMPLETED),
            slot(slotId = 2L, minuteOfDay = 21 * 60),
        )

        val sections = groupTodayRows(listOf(multiSlot), TODAY, ZONE, NOW)

        assertEquals(listOf(TodaySectionKind.LATER), sections.map { it.kind })
    }

    @Test
    fun `an empty group produces no section at all`() {
        val done = row(1, slot(minuteOfDay = 8 * 60, status = EntryStatus.COMPLETED))

        val sections = groupTodayRows(listOf(done), TODAY, ZONE, NOW)

        assertEquals(listOf(TodaySectionKind.DONE), sections.map { it.kind })
        assertEquals(false, sections.any { it.kind == TodaySectionKind.NOW })
        assertEquals(false, sections.any { it.kind == TodaySectionKind.LATER })
    }

    @Test
    fun `no rows at all produces no sections`() {
        assertEquals(emptyList(), groupTodayRows(emptyList(), TODAY, ZONE, NOW))
    }
}
