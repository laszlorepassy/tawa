package hu.repassylaszlo.tawa.practice

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import hu.repassylaszlo.tawa.core.data.AppDatabase
import hu.repassylaszlo.tawa.core.data.entity.EntryEntity
import io.mockk.verify
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

private const val ENTRY_COUNT = 3

@RunWith(AndroidJUnit4::class)
class PracticeRepositoryDeleteTest {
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
    fun deletingAPracticeWithHistoryRemovesItAndEveryChildRow() = runBlocking {
        val practiceId = repository.create(newPractice(name = "Read"))
        val slotId = fixture.insertEnabledSlot(practiceId)
        fixture.occurrencePlanner.replanAll()
        repeat(ENTRY_COUNT) { index ->
            database.entryDao().insert(entryFor(practiceId, slotId, "2026-09-0${index + 1}"))
        }
        assertTrue(
            "arrange failed: the practice must have armed occurrences before deletion proves anything",
            fixture.armedOccurrenceDates(practiceId).isNotEmpty(),
        )

        repository.delete(practiceId)

        assertNull(database.practiceDao().findById(practiceId))
        assertTrue(database.reminderSlotDao().findByPracticeId(practiceId).isEmpty())
        assertTrue(database.entryDao().findByPracticeId(practiceId).isEmpty())
        assertTrue(database.reminderOccurrenceDao().findByPracticeId(practiceId).isEmpty())
    }

    @Test
    fun deletingAPracticeCancelsEveryArmedOccurrenceItHad() = runBlocking {
        val practiceId = repository.create(newPractice(name = "Read"))
        fixture.insertEnabledSlot(practiceId)
        fixture.occurrencePlanner.replanAll()
        val armedIds = database.reminderOccurrenceDao().findByPracticeId(practiceId).map { it.id }
        assertTrue("arrange failed: the practice must have armed occurrences to cancel", armedIds.isNotEmpty())

        repository.delete(practiceId)

        armedIds.forEach { id -> verify(exactly = 1) { fixture.alarmScheduler.cancel(id) } }
    }

    @Test
    fun deletingOnePracticeLeavesAnArchivedPracticeCompletelyUnchanged() = runBlocking {
        val archivedId = repository.create(newPractice(name = "Meditate"))
        val archivedSlotId = fixture.insertEnabledSlot(archivedId)
        database.entryDao().insert(entryFor(archivedId, archivedSlotId, "2026-09-01"))
        repository.setArchived(archivedId, true)
        val archivedBefore = requireNotNull(database.practiceDao().findById(archivedId))
        val entriesBefore = database.entryDao().findByPracticeId(archivedId)

        val activeId = repository.create(newPractice(name = "Read"))

        repository.delete(activeId)

        val archivedAfter = requireNotNull(database.practiceDao().findById(archivedId))
        assertEquals(
            "deleting an unrelated practice must not flip the archived flag",
            archivedBefore.archived,
            archivedAfter.archived,
        )
        assertEquals(
            "deleting an unrelated practice must not touch the archive stamp",
            archivedBefore.archivedAt,
            archivedAfter.archivedAt,
        )
        assertEquals(
            "deleting an unrelated practice must not touch its entry history",
            entriesBefore,
            database.entryDao().findByPracticeId(archivedId),
        )
        assertNull("the deleted practice itself must still be gone", database.practiceDao().findById(activeId))
    }

    @Test
    fun deletingAZeroEntryPracticeBehavesTheSameMinusEntries() = runBlocking {
        val practiceId = repository.create(newPractice(name = "Read"))
        fixture.insertEnabledSlot(practiceId)
        fixture.occurrencePlanner.replanAll()
        assertTrue(database.entryDao().findByPracticeId(practiceId).isEmpty())

        repository.delete(practiceId)

        assertNull(database.practiceDao().findById(practiceId))
        assertTrue(database.reminderSlotDao().findByPracticeId(practiceId).isEmpty())
        assertTrue(database.reminderOccurrenceDao().findByPracticeId(practiceId).isEmpty())
    }

    private fun entryFor(practiceId: Long, slotId: Long, date: String) = EntryEntity(
        practiceId = practiceId,
        date = date,
        slotId = slotId,
        status = "COMPLETED",
        value = null,
        answeredAt = "${date}T08:00:00Z",
        source = "IN_APP",
    )
}
