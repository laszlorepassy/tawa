package hu.repassylaszlo.tawa.domain

import hu.repassylaszlo.tawa.domain.model.DailyGoal
import hu.repassylaszlo.tawa.domain.model.Entry
import hu.repassylaszlo.tawa.domain.model.EntryStatus
import hu.repassylaszlo.tawa.domain.model.PracticeType
import hu.repassylaszlo.tawa.domain.model.highestDailyGoal
import hu.repassylaszlo.tawa.domain.model.suggestedDailyGoal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate

/** The daily goal: reminder times are opportunities, only what was done counts. */
class DailyGoalTest {
    private val today = LocalDate(2026, 12, 21)
    private val sixADay = DailyGoal(target = 6)

    private fun sittings(daysAgo: Long, count: Int) = List(count) {
        Entry(practiceId = 1L, date = today.minusDays(daysAgo), slotId = it.toLong(), status = EntryStatus.COMPLETED)
    }

    private fun malas(daysAgo: Long, count: Int?) =
        Entry(1L, today.minusDays(daysAgo), slotId = null, status = EntryStatus.COMPLETED, value = count)

    @Test
    fun `the suggested goal is the number of reminder times, capped at six`() {
        assertEquals(listOf(1, 1, 5, 6, 6), listOf(0, 1, 5, 6, 8).map(::suggestedDailyGoal))
    }

    @Test
    fun `six of eight opportunities meet a goal of six`() {
        val progress = sixADay.progressOn(today, sittings(0, 6))

        assertTrue(progress.met)
        assertEquals(6, progress.done)
    }

    @Test
    fun `a no adds nothing and takes nothing away`() {
        val declined = Entry(1L, today, slotId = 9L, status = EntryStatus.MISSED)

        assertEquals(sixADay.progressOn(today, sittings(0, 4)), sixADay.progressOn(today, sittings(0, 4) + declined))
    }

    @Test
    fun `what is only done or not counts by the times, and no more can be asked for than its reminders`() {
        val goal = DailyGoal(target = 2, type = PracticeType.UNTIMED)

        assertFalse(goal.progressOn(today, sittings(0, 1)).met)
        assertTrue(goal.progressOn(today, sittings(0, 2)).met)
        assertEquals(listOf(1, 1, 3), listOf(0, 1, 3).map { highestDailyGoal(PracticeType.UNTIMED, it) })
        assertEquals(highestDailyGoal(PracticeType.COUNT, 0), highestDailyGoal(PracticeType.TIMED, 3))
    }

    @Test
    fun `malas are summed and a mala answer without a number adds nothing`() {
        val goal = DailyGoal(target = 10, type = PracticeType.COUNT)
        val progress = goal.progressOn(today, listOf(malas(0, 7), malas(0, 2), malas(0, null), malas(1, 50)))

        assertEquals(9, progress.done)
        assertFalse(progress.met)
    }
}
