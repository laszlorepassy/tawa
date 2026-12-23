package hu.repassylaszlo.tawa.tracking

import hu.repassylaszlo.tawa.domain.model.DailyGoal
import hu.repassylaszlo.tawa.domain.model.DayStatus
import hu.repassylaszlo.tawa.domain.model.EntryStatus
import hu.repassylaszlo.tawa.domain.model.PracticeType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private const val COLOR_ARGB = 0xFF7D9CC4.toInt()

private fun slot(minuteOfDay: Int?, status: EntryStatus = EntryStatus.UNKNOWN) =
    TodaySlot(
        slotId = minuteOfDay?.toLong(),
        minuteOfDay = minuteOfDay,
        status = status,
        occurrenceId = null,
    )

private fun row(id: Long, vararg slots: TodaySlot, goal: DailyGoal = DailyGoal()): TodayPracticeRow {
    val completed = slots.filter { it.status == EntryStatus.COMPLETED }
    val done = if (goal.type == PracticeType.COUNT) completed.sumOf { it.value ?: 0 } else completed.size
    return TodayPracticeRow(
        practiceId = id,
        practiceName = "Practice $id",
        dayStatus = if (done >= goal.target) DayStatus.ALL_COMPLETED else DayStatus.PENDING,
        colorArgb = COLOR_ARGB,
        slots = slots.toList(),
        goal = goal,
        done = done,
    )
}

class TodayProgressTest {
    @Test
    fun `no practices reads zero of zero`() {
        assertEquals(TodayProgress(answered = 0, total = 0), todayProgress(emptyList()))
    }

    @Test
    fun `a practice is settled once its goal is met or every slot is answered`() {
        val rows = listOf(
            row(1, slot(480, EntryStatus.COMPLETED)),
            row(2, slot(480, EntryStatus.COMPLETED), slot(720), goal = DailyGoal(2)),
            row(3, slot(480, EntryStatus.MISSED), slot(720, EntryStatus.SKIPPED)),
            row(4, slot(480, EntryStatus.COMPLETED), slot(720)),
            row(5, slot(1140)),
        )

        assertEquals(TodayProgress(answered = 3, total = 5), todayProgress(rows))
    }

    @Test
    fun `the fraction is answered over total and zero when nothing is shown`() {
        assertEquals(0.4f, TodayProgress(answered = 2, total = 5).fraction)
        assertEquals(0f, TodayProgress(answered = 0, total = 0).fraction)
    }

    @Test
    fun `the line counts what was done against the goal and names the earliest unanswered time`() {
        val progress = reminderProgress(
            row(
                1,
                slot(480, EntryStatus.COMPLETED), slot(600, EntryStatus.MISSED), slot(1140), slot(780),
                goal = DailyGoal(3),
            ),
        )

        assertEquals(ReminderProgress(done = 1, target = 3, nextMinuteOfDay = 780), progress)
    }

    @Test
    fun `no next time once every slot is answered`() {
        val progress = reminderProgress(
            row(1, slot(480, EntryStatus.COMPLETED), slot(1140, EntryStatus.MISSED), goal = DailyGoal(2)),
        )

        assertEquals(1, progress.done)
        assertNull(progress.nextMinuteOfDay)
    }

    @Test
    fun `no next time once the goal is met`() {
        val progress = reminderProgress(row(1, slot(480, EntryStatus.COMPLETED), slot(1140)))

        assertEquals(1, progress.done)
        assertNull(progress.nextMinuteOfDay)
    }

    @Test
    fun `a mantra practice adds up the malas of its slots`() {
        val progress = reminderProgress(
            row(
                1,
                slot(480, EntryStatus.COMPLETED).copy(value = 3),
                slot(600, EntryStatus.COMPLETED).copy(value = 2),
                slot(780),
                goal = DailyGoal(10, PracticeType.COUNT),
            ),
        )

        assertEquals(ReminderProgress(done = 5, target = 10, nextMinuteOfDay = 780), progress)
    }

    @Test
    fun `only a whole number above zero is a mala count`() {
        assertEquals(12, parseMalaCount(" 12 "))
        listOf("", "0", "-3", "2.5", "10000", "x").forEach { assertNull(parseMalaCount(it), it) }
    }
}
