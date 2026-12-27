package hu.repassylaszlo.tawa.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

/** The domain types: practices, reminder times and entry states. */
class ModelTest {
    @Test
    fun `Practice carries all fields including nullable notes and archivedAt`() {
        val practice = Practice(
            id = 1L,
            name = "Drink water",
            colorArgb = 0xFF00FF00.toInt(),
            notes = null,
            archived = false,
            archivedAt = null,
            createdAt = Instant.parse("2026-01-01T00:00:00Z"),
        )
        assertEquals("Drink water", practice.name)
        assertNull(practice.notes)
        assertNull(practice.archivedAt)
    }

    @Test
    fun `ReminderSlot carries an independent minuteOfDay and enabled flag`() {
        val slot = ReminderSlot(id = 10L, practiceId = 1L, minuteOfDay = 8 * 60, enabled = true)
        assertEquals(480, slot.minuteOfDay)
    }

    @Test
    fun `EntryStatus has exactly four values`() {
        assertEquals(
            setOf("COMPLETED", "MISSED", "SKIPPED", "UNKNOWN"),
            EntryStatus.entries.map { it.name }.toSet(),
        )
    }

    @Test
    fun `Entry defaults value and answeredAt to null and carries a nullable slotId`() {
        val entry = Entry(
            practiceId = 1L,
            date = LocalDate(2026, 9, 1),
            slotId = null,
            status = EntryStatus.UNKNOWN,
        )
        assertNull(entry.value)
        assertNull(entry.answeredAt)
        assertNull(entry.slotId)
    }

    @Test
    fun `DayStatus has exactly the four rollup outcomes`() {
        assertEquals(
            setOf("ALL_COMPLETED", "PARTIAL", "ALL_SKIPPED", "PENDING"),
            DayStatus.entries.map { it.name }.toSet(),
        )
    }
}
