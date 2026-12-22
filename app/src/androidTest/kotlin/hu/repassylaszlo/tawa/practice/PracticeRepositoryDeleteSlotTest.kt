package hu.repassylaszlo.tawa.practice

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import hu.repassylaszlo.tawa.core.data.AppDatabase
import hu.repassylaszlo.tawa.core.data.entity.EntryEntity
import hu.repassylaszlo.tawa.core.data.entity.PracticeEntity
import hu.repassylaszlo.tawa.core.data.entity.ReminderSlotEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PracticeRepositoryDeleteSlotTest {
    private lateinit var fixture: PracticeRepositoryTestFixture
    private val database: AppDatabase get() = fixture.database
    private val repository: PracticeRepository get() = fixture.practiceRepository

    @Before
    fun setUp() {
        fixture = PracticeRepositoryTestFixture(ApplicationProvider.getApplicationContext<Context>())
    }

    @After
    fun tearDown() = fixture.close()

    @Test
    fun deletingASlotKeepsWhatWasDoneAtItAsAnExtra() = runBlocking {
        val practiceId = database.practiceDao().insert(
            PracticeEntity(
                name = "Read",
                colorArgb = 0,
                notes = null,
                archivedAt = null,
                createdAt = "2026-01-01T00:00:00Z",
            ),
        )
        val slotId = database.reminderSlotDao().insert(
            ReminderSlotEntity(practiceId = practiceId, minuteOfDay = 480, enabled = true),
        )
        database.entryDao().insert(
            EntryEntity(
                practiceId = practiceId,
                date = "2026-09-01",
                slotId = slotId,
                status = "COMPLETED",
                value = null,
                answeredAt = "2026-09-01T08:00:00Z",
                source = "IN_APP",
            ),
        )

        repository.deleteSlot(practiceId, slotId)

        assertTrue(database.reminderSlotDao().findByPracticeId(practiceId).isEmpty())
        val kept = database.entryDao().findByPracticeId(practiceId).single()
        assertEquals(Triple(-1L, "COMPLETED", 480), Triple(kept.slotId, kept.status, kept.minuteOfDay))
    }

    @Test
    fun deletingASlotLeavesOtherSlotsEntriesUntouched() = runBlocking {
        val practiceId = database.practiceDao().insert(
            PracticeEntity(
                name = "Read",
                colorArgb = 0,
                notes = null,
                archivedAt = null,
                createdAt = "2026-01-01T00:00:00Z",
            ),
        )
        val deletedSlotId = database.reminderSlotDao().insert(
            ReminderSlotEntity(practiceId = practiceId, minuteOfDay = 480, enabled = true),
        )
        val keptSlotId = database.reminderSlotDao().insert(
            ReminderSlotEntity(practiceId = practiceId, minuteOfDay = 1200, enabled = true),
        )
        database.entryDao().insert(
            EntryEntity(
                practiceId = practiceId,
                date = "2026-09-01",
                slotId = deletedSlotId,
                status = "MISSED",
                value = null,
                answeredAt = "2026-09-01T08:00:00Z",
                source = "IN_APP",
            ),
        )
        database.entryDao().insert(
            EntryEntity(
                practiceId = practiceId,
                date = "2026-09-01",
                slotId = keptSlotId,
                status = "MISSED",
                value = null,
                answeredAt = "2026-09-01T20:05:00Z",
                source = "SWEEP",
            ),
        )

        repository.deleteSlot(practiceId, deletedSlotId)

        val remainingEntries = database.entryDao().findByPracticeId(practiceId)
        assertTrue(remainingEntries.size == 1)
        assertTrue(remainingEntries.single().slotId == keptSlotId)
    }
}
