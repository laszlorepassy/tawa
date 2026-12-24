package hu.repassylaszlo.tawa.core.data.mapper

import hu.repassylaszlo.tawa.core.data.entity.EntryEntity
import hu.repassylaszlo.tawa.core.data.entity.PracticeEntity
import hu.repassylaszlo.tawa.domain.model.Entry
import hu.repassylaszlo.tawa.domain.model.EntryStatus
import hu.repassylaszlo.tawa.domain.model.Practice
import hu.repassylaszlo.tawa.domain.model.PracticeType
import hu.repassylaszlo.tawa.domain.model.ReminderSlot
import java.time.Instant
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class MappersTest {
    @Test
    fun `practice round-trips through its entity`() {
        val practice = Practice(
            id = 7,
            name = "Meditate",
            colorArgb = -1,
            notes = null,
            archived = true,
            archivedAt = LocalDate.of(2026, 9, 10),
            createdAt = Instant.parse("2026-01-01T08:00:00Z"),
            timerMinutes = 25,
            practiceType = PracticeType.COUNT,
            dailyGoal = 12,
            mantraGoal = 100_000,
        )

        assertEquals(practice, practice.toEntity().toDomain())
    }

    @Test
    fun `practice with null archivedAt round-trips`() {
        val entity = PracticeEntity(
            id = 1,
            name = "Drink water",
            colorArgb = 0,
            notes = null,
            archived = false,
            archivedAt = null,
            createdAt = "2026-01-01T00:00:00Z",
        )

        assertNull(entity.toDomain().archivedAt)
    }

    @Test
    fun `reminder slot round-trips through its entity`() {
        val slot = ReminderSlot(id = 10, practiceId = 1, minuteOfDay = 480, enabled = true, timerMinutes = 10)

        assertEquals(slot, slot.toEntity().toDomain())
    }

    @Test
    fun `entry slotId sentinel zero maps to domain null`() {
        val entity = EntryEntity(
            practiceId = 1,
            date = "2026-09-01",
            slotId = 0,
            status = "COMPLETED",
            value = null,
            answeredAt = "2026-09-01T08:00:00Z",
            source = "IN_APP",
        )

        assertNull(entity.toDomain().slotId)
    }

    @Test
    fun `entry domain null slotId maps to entity sentinel zero`() {
        val entry = Entry(
            practiceId = 1,
            date = LocalDate.of(2026, 9, 1),
            slotId = null,
            status = EntryStatus.COMPLETED,
            answeredAt = Instant.parse("2026-09-01T08:00:00Z"),
        )

        assertEquals(0L, entry.toEntity(source = "IN_APP").slotId)
    }

    @Test
    fun `entry with a real slotId round-trips without becoming the sentinel`() {
        val entry = Entry(
            practiceId = 1,
            date = LocalDate.of(2026, 9, 1),
            slotId = 10,
            status = EntryStatus.MISSED,
            answeredAt = Instant.parse("2026-09-01T08:00:00Z"),
        )

        assertEquals(entry, entry.toEntity(source = "SWEEP").toDomain())
    }

    @Test
    fun `mapping an UNKNOWN entry to an entity is rejected`() {
        val entry = Entry(
            practiceId = 1,
            date = LocalDate.of(2026, 9, 1),
            slotId = null,
            status = EntryStatus.UNKNOWN,
        )

        assertFailsWith<IllegalArgumentException> { entry.toEntity(source = "IN_APP") }
    }

    @Test
    fun `mapping a persisted UNKNOWN status back to domain is rejected`() {
        val entity = EntryEntity(
            practiceId = 1,
            date = "2026-09-01",
            slotId = 0,
            status = "UNKNOWN",
            value = null,
            answeredAt = "2026-09-01T08:00:00Z",
            source = "IN_APP",
        )

        assertFailsWith<IllegalArgumentException> { entity.toDomain() }
    }
}
