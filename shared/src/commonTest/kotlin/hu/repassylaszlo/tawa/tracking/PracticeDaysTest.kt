package hu.repassylaszlo.tawa.tracking

import hu.repassylaszlo.tawa.core.data.dao.DoneEntry
import hu.repassylaszlo.tawa.domain.model.PracticeType
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PracticeDaysTest {
    private fun done(date: String, practiceId: Long, slotId: Long = 0, time: Int? = null, minutes: Int? = null) =
        DoneEntry(practiceId, "Practice $practiceId", 0, "TIMED", date, slotId, time, value = null, minutes = minutes)

    @Test
    fun `sittings are gathered by day and practice, and only known minutes are added up`() {
        val days = practiceDays(
            listOf(
                done("2026-12-02", 1, slotId = 5, time = 420, minutes = 10).copy(note = "Calm"),
                done("2026-12-02", 1, slotId = 6, time = 720),
                done("2026-12-02", 1, slotId = -1, minutes = 15),
                done("2026-12-02", 2),
                done("2026-12-01", 1, slotId = 5, time = 420),
            ),
        )

        assertEquals(listOf("2026-12-02", "2026-12-01").map(LocalDate::parse), days.map { it.date })
        val (first, second) = days.first().practices
        assertEquals(
            listOf(
                DoneSitting(420, false, 10, note = "Calm", slotId = 5),
                DoneSitting(720, false, null, slotId = 6),
                DoneSitting(null, true, 15, slotId = -1),
            ),
            first.sittings,
        )
        assertEquals(25, first.minutes)
        assertNull(second.minutes)
        assertNull(days.last().practices.single().minutes)
    }

    @Test
    fun `a sitting stopped early adds its minutes but is not counted`() {
        val stopped = done("2026-12-02", 1, slotId = -1, minutes = 3).copy(interrupted = true)

        val practice = practiceDays(listOf(done("2026-12-02", 1, minutes = 10), stopped)).single().practices.single()

        assertEquals(1, practice.completed)
        assertEquals(13, practice.minutes)
    }

    @Test
    fun `what is only done or not is counted by its times`() {
        val yoga = done("2026-12-02", 4).copy(practiceType = "UNTIMED")

        val practice = practiceDays(listOf(yoga, yoga.copy(slotId = -1))).single().practices.single()

        assertEquals(PracticeType.UNTIMED, practice.type)
        assertEquals(2, practice.completed)
        assertNull(practice.minutes)
    }

    @Test
    fun `malas of a day are one number`() {
        val mantra = done("2026-12-02", 3).copy(practiceType = "COUNT")

        val day = practiceDays(listOf(mantra.copy(value = 5), mantra.copy(value = 2), mantra)).single()

        assertEquals(7, day.practices.single().malas)
    }
}
