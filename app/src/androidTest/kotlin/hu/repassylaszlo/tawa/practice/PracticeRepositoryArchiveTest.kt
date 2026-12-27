package hu.repassylaszlo.tawa.practice

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import hu.repassylaszlo.tawa.domain.minusDays
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

private const val ARCHIVED_DAYS = 5L

@RunWith(AndroidJUnit4::class)
class PracticeRepositoryArchiveTest {
    private lateinit var fixture: PracticeRepositoryTestFixture
    private val repository: PracticeRepository get() = fixture.practiceRepository

    @Before
    fun setUp() {
        fixture = PracticeRepositoryTestFixture(ApplicationProvider.getApplicationContext<Context>())
    }

    @After
    fun tearDown() = fixture.close()

    @Test
    fun archivingRoundTripsThroughTheStoredFlagAndTheObservedList() = runBlocking {
        val today = fixture.timeProvider.today()
        val id = repository.create(newPractice(name = "Read"))
        assertEquals(listOf(false), repository.observeAll().first().map { it.archived })

        repository.setArchived(id, true)

        val archived = requireNotNull(repository.findById(id))
        assertTrue(archived.archived)
        assertEquals(
            "archiving must stamp the archive date",
            today,
            archived.archivedAt,
        )
        assertEquals(listOf(true), repository.observeAll().first().map { it.archived })
        assertTrue(
            "the practice list's active filter reads exactly this flag off observeAll()",
            repository.observeAll().first().none { !it.archived },
        )

        repository.setArchived(id, false)

        val restored = requireNotNull(repository.findById(id))
        assertFalse(restored.archived)
        assertNull("un-archiving must clear the archive date, not leave a stale one", restored.archivedAt)
        assertEquals(listOf(false), repository.observeAll().first().map { it.archived })
    }

    @Test
    fun archivingCancelsEveryArmedOccurrence() = runBlocking {
        val id = repository.create(newPractice(name = "Read"))
        fixture.insertEnabledSlot(id)
        fixture.occurrencePlanner.replanAll()
        assertTrue(
            "arrange failed: the practice must have armed occurrences to cancel",
            fixture.armedOccurrenceDates(id).isNotEmpty(),
        )

        repository.setArchived(id, true)

        assertTrue(
            "an archived practice must fire no reminder at all",
            fixture.database.reminderOccurrenceDao().findByPracticeId(id).isEmpty(),
        )
    }

    @Test
    fun unArchivingResumesFromTodayAndBackFillsNothing() = runBlocking {
        val today = fixture.timeProvider.today()
        val id = repository.create(newPractice(name = "Read"))
        fixture.insertEnabledSlot(id)
        repository.setArchived(id, true)
        backdateArchive(id, today.minusDays(ARCHIVED_DAYS))
        assertTrue(fixture.database.reminderOccurrenceDao().findByPracticeId(id).isEmpty())

        repository.setArchived(id, false)

        val planned = fixture.database.reminderOccurrenceDao().findByPracticeId(id)
        assertTrue("un-archiving must resume reminder scheduling", planned.isNotEmpty())
        val backFilled = planned.map { LocalDate.parse(it.scheduledDate) }.filter { it < today }
        assertEquals("no reminder may be planned inside the archived window", emptyList<LocalDate>(), backFilled)
        assertTrue(
            "no Entry may be retroactively created for the archived window",
            fixture.database.entryDao().findByPracticeId(id).isEmpty(),
        )
    }

    /** As if the practice had been archived for a while already. */
    private suspend fun backdateArchive(practiceId: Long, archivedAt: LocalDate) {
        val stored = requireNotNull(fixture.database.practiceDao().findById(practiceId))
        fixture.database.practiceDao().update(stored.copy(archivedAt = archivedAt.toString()))
    }
}
