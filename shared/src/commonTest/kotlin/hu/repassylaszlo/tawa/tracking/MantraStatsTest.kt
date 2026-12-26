package hu.repassylaszlo.tawa.tracking

import hu.repassylaszlo.tawa.core.data.dao.MalaDay
import hu.repassylaszlo.tawa.core.data.dao.MalaPractice
import hu.repassylaszlo.tawa.domain.plusDays
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.datetime.LocalDate

private val TODAY: LocalDate = LocalDate(2026, 9, 10)

class MantraStatsTest {
    @Test
    fun `the total holds earlier malas, the days only recorded ones`() {
        val stats = mantraStats(
            practices = listOf(
                MalaPractice(1, "Vajrasattva", colorArgb = 0, malaOffset = 100, looseMantras = 8, mantraGoal = 100_000),
            ),
            recorded = listOf(
                MalaDay(practiceId = 1, date = "2026-09-10", malas = 2, extras = 1),
                MalaDay(practiceId = 1, date = "2026-09-04", malas = 3),
                MalaDay(practiceId = 1, date = "2026-09-03", malas = 5),
                MalaDay(practiceId = 2, date = "2026-09-10", malas = 7),
            ),
            today = TODAY,
        ).single()

        assertEquals(110, stats.total)
        assertEquals(11_888L, stats.mantras)
        assertEquals(100_000, stats.mantraGoal)
        assertEquals(2, stats.today)
        assertEquals(5, stats.week)
        assertEquals(1, stats.todayExtras)
        assertEquals(listOf(3, 0, 0, 0, 0, 0, 2), stats.days.map { it.malas })
        assertEquals(TODAY, stats.days.last().date)
        assertEquals(TODAY, stats.lastDay)
        assertEquals(listOf(2, 0, 0, 0, 0, 0, 3, 5), stats.history.map { it.malas })
        assertEquals(LocalDate(2026, 9, 3), stats.history.last().date)
    }

    @Test
    fun `the total to be follows the new number of any day`() {
        fun stats(offset: Int) = mantraStats(
            practices = listOf(MalaPractice(1, "Vajrasattva", colorArgb = 0, malaOffset = offset)),
            recorded = listOf(MalaDay(1, "2026-09-10", malas = 2), MalaDay(1, "2026-08-01", malas = 5)),
            today = TODAY,
        ).single()

        val august = LocalDate(2026, 8, 1)
        assertEquals(listOf(2, 5, 0), listOf(TODAY, august, august.plusDays(1)).map(stats(100)::malasOn))
        assertEquals(108, stats(100).totalWith(TODAY, 3))
        assertEquals(102, stats(100).totalWith(august, 0))
        assertEquals(111, stats(100).totalWith(august.plusDays(1), 4))
        // Ten malas are missing from the days: the first three new ones only fill that.
        assertEquals(0, stats(-10).total)
        assertEquals(0, stats(-10).totalWith(TODAY, 5))
        assertEquals(1, stats(-10).totalWith(TODAY, 6))
    }

    @Test
    fun `a practice with nothing recorded stands at zero, and no practice gives no row`() {
        val stats = mantraStats(listOf(MalaPractice(1, "Bodhicitta", 0, 0)), emptyList(), TODAY).single()

        assertEquals(0, stats.total)
        assertEquals(List(7) { 0 }, stats.days.map { it.malas })
        assertEquals(emptyList(), mantraStats(emptyList(), emptyList(), TODAY))
    }
}
