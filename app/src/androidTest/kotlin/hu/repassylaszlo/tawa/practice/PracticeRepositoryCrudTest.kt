package hu.repassylaszlo.tawa.practice

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import hu.repassylaszlo.tawa.domain.model.ReminderSlot
import hu.repassylaszlo.tawa.domain.plusDays
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PracticeRepositoryCrudTest {
    private lateinit var fixture: PracticeRepositoryTestFixture
    private val repository: PracticeRepository get() = fixture.practiceRepository

    @Before
    fun setUp() {
        fixture = PracticeRepositoryTestFixture(ApplicationProvider.getApplicationContext<Context>())
    }

    @After
    fun tearDown() = fixture.close()

    @Test
    fun creatingAPracticePersistsItUnderTheReturnedId() = runBlocking {
        val id = repository.create(newPractice(name = "Read"))

        assertTrue("create must return the real row id, not the 0 sentinel", id > 0)
        val stored = requireNotNull(repository.findById(id)) { "created practice must be findable by id" }
        assertEquals(id, stored.id)
        assertEquals("Read", stored.name)
        assertFalse(stored.archived)
        assertEquals(listOf(id), repository.observeAll().first().map { it.id })
    }

    @Test
    fun updatingAPracticeChangesItsStoredFields() = runBlocking {
        val id = repository.create(newPractice(name = "Read"))
        val stored = requireNotNull(repository.findById(id))

        repository.update(
            stored.copy(name = "Read at night", notes = "20 pages", colorArgb = UPDATED_COLOR_ARGB),
        )

        val updated = requireNotNull(repository.findById(id))
        assertEquals("Read at night", updated.name)
        assertEquals("20 pages", updated.notes)
        assertEquals(UPDATED_COLOR_ARGB, updated.colorArgb)
    }

    @Test
    fun earlierMalasStayUnlessTheyAreChanged() = runBlocking {
        val id = repository.create(newPractice(), earlierMalas = 50_000)
        val stored = requireNotNull(repository.findById(id))
        assertEquals(50_000, repository.findEarlierMalas(id))

        repository.update(stored.copy(name = "Read at night"))
        assertEquals(50_000, repository.findEarlierMalas(id))

        repository.update(stored, earlierMalas = 0)
        assertEquals(0, repository.findEarlierMalas(id))
    }

    @Test
    fun editingTheRemindersReplansAsPartOfTheSameWrite() = runBlocking {
        val today = fixture.timeProvider.today()
        val id = repository.create(
            newPractice(name = "Read"),
        )
        val stored = requireNotNull(repository.findById(id))
        val slotId = fixture.insertEnabledSlot(id)
        assertTrue(
            "no reschedule trigger has fired since the slot appeared, so nothing may be armed yet",
            fixture.armedOccurrenceDates(id).isEmpty(),
        )

        val slot = ReminderSlot(id = slotId, practiceId = id, minuteOfDay = MORNING_MINUTE_OF_DAY, enabled = true)
        repository.update(stored, listOf(slot))

        val armed = fixture.armedOccurrenceDates(id)
        // The time has passed today, so the alarms begin tomorrow.
        val dailyHorizon = (1L..3L).map { today.plusDays(it).toString() }
        assertTrue(
            "update must run replanAll() inside its own transaction, seeing the just-synced slot; " +
                "armed dates were $armed",
            armed.sorted() == dailyHorizon,
        )
    }

    @Test
    fun creatingADailyPracticeWithAReminderTimeArmsAnOccurrence() = runBlocking {
        val slot = ReminderSlot(id = 0L, practiceId = 0L, minuteOfDay = MORNING_MINUTE_OF_DAY, enabled = true)

        val id = repository.create(newPractice(name = "Stretch"), listOf(slot))

        assertTrue(
            "a practice saved with a reminder time must arm at least one occurrence",
            fixture.armedOccurrenceDates(id).isNotEmpty(),
        )
    }

    @Test
    fun creatingADailyPracticeWithNoReminderTimeIsAcceptedAndArmsNothing() = runBlocking {
        val id = repository.create(newPractice(name = "Stretch"))

        assertEquals("Stretch", requireNotNull(repository.findById(id)).name)
        assertTrue(
            "a practice saved with no reminder time (D7/OA-3) must arm nothing",
            fixture.armedOccurrenceDates(id).isEmpty(),
        )
    }
}

private const val MORNING_MINUTE_OF_DAY = 480
private const val UPDATED_COLOR_ARGB = 0xFFE53935.toInt()
