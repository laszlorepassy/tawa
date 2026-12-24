package hu.repassylaszlo.tawa.tracking

import hu.repassylaszlo.tawa.domain.model.PracticeType
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PracticePeriodTest {
    private fun day(date: String, vararg practices: PracticeOfDay) =
        PracticeDay(LocalDate.parse(date), practices.toList())

    private fun sat(id: Long, vararg sittings: DoneSitting) =
        PracticeOfDay(id, "Practice $id", 0, PracticeType.TIMED, sittings.toList(), malas = 0)

    private fun counted(id: Long, malas: Int) =
        PracticeOfDay(id, "Practice $id", 0, PracticeType.COUNT, listOf(DoneSitting(null, true, null)), malas)

    private fun sitting(minutes: Int?, interrupted: Boolean = false) =
        DoneSitting(null, extra = false, minutes = minutes, interrupted = interrupted)

    /** A Saturday, a Sunday and a Monday, over the end of a month. */
    private val days = listOf(
        day("2026-06-01", sat(1, sitting(10), sitting(null)), counted(2, 3)),
        day("2026-05-31", counted(2, 4), sat(1, sitting(3, interrupted = true))),
        day("2026-05-30", sat(1, sitting(20))),
    )

    @Test
    fun `a week adds up its days, each practice by itself`() {
        val (later, earlier) = practiceWeeks(days, DayOfWeek.MONDAY)

        assertEquals(LocalDate.parse("2026-06-01") to LocalDate.parse("2026-06-07"), later.first to later.last)
        assertEquals(LocalDate.parse("2026-05-25") to LocalDate.parse("2026-05-31"), earlier.first to earlier.last)
        assertEquals(listOf(1L, 2L), earlier.practices.map { it.practiceId })
        val (sat, counted) = earlier.practices
        // Stopped early: its minutes count, the sitting does not.
        assertEquals(1, sat.completed)
        assertEquals(23, sat.minutes)
        assertEquals(4, counted.malas)
        assertNull(counted.minutes)
    }

    @Test
    fun `the first day of the week decides where a Sunday belongs`() {
        val weeks = practiceWeeks(days, DayOfWeek.SUNDAY)

        assertEquals(listOf("2026-05-31", "2026-05-24").map(LocalDate::parse), weeks.map { it.first })
        assertEquals(7, weeks.first().practices.last().malas)
    }

    @Test
    fun `a month adds up its days`() {
        val (june, may) = practiceMonths(days)

        assertEquals(LocalDate.parse("2026-06-01") to LocalDate.parse("2026-06-30"), june.first to june.last)
        assertEquals(2, june.practices.first().completed)
        assertEquals(10, june.practices.first().minutes)
        assertEquals(23, may.practices.first().minutes)
        assertEquals(emptyList<PracticePeriod>(), practiceMonths(emptyList()))
    }

    @Test
    fun `the calendar has whole weeks with only the days of its month`() {
        val may = calendarWeeks(YearMonth.of(2026, 5), DayOfWeek.MONDAY)

        assertEquals(5, may.size)
        assertEquals(List(4) { null } + listOf(1, 2, 3), may.first().map { it?.dayOfMonth })
        assertEquals((25..31).toList(), may.last().map { it?.dayOfMonth })
        assertEquals(6, calendarWeeks(YearMonth.of(2026, 5), DayOfWeek.SUNDAY).size)
        assertEquals((1..31).toList(), may.flatten().mapNotNull { it?.dayOfMonth })
    }
}
