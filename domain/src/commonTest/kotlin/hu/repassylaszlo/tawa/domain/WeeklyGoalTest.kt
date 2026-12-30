package hu.repassylaszlo.tawa.domain

import hu.repassylaszlo.tawa.domain.model.DailyGoal
import hu.repassylaszlo.tawa.domain.model.Entry
import hu.repassylaszlo.tawa.domain.model.EntryStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate

class WeeklyGoalTest {
    private val monday = LocalDate(2026, 12, 21)
    private val sunday = LocalDate(2026, 12, 27)
    private val once = DailyGoal()

    private fun sitting(date: LocalDate, slot: Long = 1L, status: EntryStatus = EntryStatus.COMPLETED) =
        Entry(practiceId = 1L, date = date, slotId = slot, status = status)

    @Test
    fun `the week runs from Monday to Sunday`() {
        assertEquals(monday..sunday, monday.goalWeek())
        assertEquals(monday..sunday, sunday.goalWeek())
    }

    @Test
    fun `days are counted, not sittings, and only those of this week`() {
        val entries = listOf(
            sitting(monday.minusDays(1)),
            sitting(monday),
            sitting(monday, slot = 2L),
            sitting(monday.plusDays(1), status = EntryStatus.SKIPPED),
            sitting(sunday),
            sitting(sunday.plusDays(1)),
        )

        val progress = once.weekProgressOn(monday.plusDays(2), days = 3, entries)

        assertEquals(WeekProgress(done = 2, target = 3), progress)
        assertFalse(progress.met)
        assertTrue(once.weekProgressOn(monday, days = 2, entries).met)
    }
}
