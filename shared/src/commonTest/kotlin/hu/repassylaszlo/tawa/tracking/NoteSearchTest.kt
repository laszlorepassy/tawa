package hu.repassylaszlo.tawa.tracking

import hu.repassylaszlo.tawa.domain.model.PracticeType
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class NoteSearchTest {
    private val days = listOf(
        day("2026-03-02", "Yoga", "Ádám came", null, " "),
        day("2026-03-01", "Meditation", "Quiet morning"),
    )

    @Test
    fun `every written note is listed, newest first`() {
        assertEquals(listOf("Ádám came", "Quiet morning"), texts(""))
    }

    @Test
    fun `the text and the practice name are searched, in small or capital letters`() {
        assertEquals(listOf("Ádám came"), texts(" ádám "))
        assertEquals(listOf("Ádám came"), texts("adam"))
        assertEquals(listOf("Quiet morning"), texts("MEDIT"))
        assertEquals(emptyList(), texts("evening"))
    }

    private fun texts(query: String) = days.sittingNotes(query).map { it.text }

    private fun day(date: String, name: String, vararg notes: String?): PracticeDay {
        val sittings = notes.mapIndexed { index, note ->
            DoneSitting(null, extra = true, minutes = null, note = note, slotId = -1L - index)
        }
        val practice = PracticeOfDay(1, name, 0, PracticeType.TIMED, sittings, malas = 0)
        return PracticeDay(LocalDate.parse(date), listOf(practice))
    }
}
