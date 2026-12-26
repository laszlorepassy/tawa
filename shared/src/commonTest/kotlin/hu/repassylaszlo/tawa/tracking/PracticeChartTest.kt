package hu.repassylaszlo.tawa.tracking

import hu.repassylaszlo.tawa.domain.model.PracticeType
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class PracticeChartTest {
    private fun day(date: String, malas: Int, vararg minutes: Int?) = PracticeDay(
        LocalDate.parse(date),
        listOf(
            PracticeOfDay(1, "Sat", 0, PracticeType.TIMED, minutes.map { DoneSitting(null, false, it) }, malas = 0),
            PracticeOfDay(2, "Counted", 0, PracticeType.COUNT, listOf(DoneSitting(null, true, null)), malas),
        ),
    )

    /** A Friday, a Thursday, the Sunday before and one in the month before. */
    private val days = listOf(
        day("2027-01-08", 1, 10, null, 5),
        day("2027-01-07", 0, null),
        day("2027-01-03", 2, 20),
        day("2026-12-27", 0, 7),
    )
    private val today = LocalDate.parse("2027-01-08")

    private fun bars(step: ChartStep, count: Int, firstDay: DayOfWeek = DayOfWeek.MONDAY) =
        chartBars(days, step, today, firstDay, count).map { Triple(it.first.toString(), it.minutes, it.malas) }

    @Test
    fun `every day up to today has a bar, one without practice too`() = assertEquals(
        listOf(
            Triple("2027-01-03", 20, 2), Triple("2027-01-04", 0, 0), Triple("2027-01-05", 0, 0),
            Triple("2027-01-06", 0, 0), Triple("2027-01-07", 0, 0), Triple("2027-01-08", 15, 1),
        ),
        bars(ChartStep.DAY, 6),
    )

    @Test
    fun `a week begins on the first day of the language`() {
        assertEquals(
            listOf(Triple("2026-12-21", 7, 0), Triple("2026-12-28", 20, 2), Triple("2027-01-04", 15, 1)),
            bars(ChartStep.WEEK, 3),
        )
        assertEquals(
            listOf(Triple("2026-12-27", 7, 0), Triple("2027-01-03", 35, 3)),
            bars(ChartStep.WEEK, 2, DayOfWeek.SUNDAY),
        )
    }

    @Test
    fun `the months go on over the end of a year`() = assertEquals(
        listOf(Triple("2026-11-01", 0, 0), Triple("2026-12-01", 7, 0), Triple("2027-01-01", 35, 3)),
        bars(ChartStep.MONTH, 3),
    )
}
