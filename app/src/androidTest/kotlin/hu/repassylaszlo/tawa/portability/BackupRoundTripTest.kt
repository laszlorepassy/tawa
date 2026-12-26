package hu.repassylaszlo.tawa.portability

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import hu.repassylaszlo.tawa.core.data.entity.EntryEntity
import hu.repassylaszlo.tawa.core.data.entity.ReminderSlotEntity
import io.mockk.verify
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

private const val SLOT_MINUTE_OF_DAY = 480

/**
 * [PortabilityTestFixture]'s clock stands at 2026-09-01T08:00:00Z, so 07:00 has passed; an alarm set for then would
 * ring at once.
 */
private const val FIXTURE_TODAY = "2026-09-01"
private const val PAST_SLOT_MINUTE_OF_DAY = 7 * 60

private fun pastReminderInstantMillis(): Long =
    Instant.parse("${FIXTURE_TODAY}T07:00:00Z").toEpochMilliseconds()

@RunWith(AndroidJUnit4::class)
class BackupRoundTripTest {
    private lateinit var fixture: PortabilityTestFixture

    @Before
    fun setUp() {
        fixture = PortabilityTestFixture(ApplicationProvider.getApplicationContext<Context>())
    }

    @After
    fun tearDown() = fixture.close()

    /** Archived practices come back too, and each entry with the new id of its slot. */
    @Test
    fun exportWipeImportRestoresPracticesSlotsAndEntriesIncludingArchivedHistory() = runBlocking {
        val activePracticeId = fixture.database.practiceDao().insert(practiceEntity(name = "Meditate"))
        val slotId = fixture.database.reminderSlotDao().insert(
            ReminderSlotEntity(practiceId = activePracticeId, minuteOfDay = SLOT_MINUTE_OF_DAY),
        )
        fixture.database.entryDao().insert(
            EntryEntity(
                practiceId = activePracticeId, date = "2026-08-30", slotId = slotId, status = "COMPLETED",
                value = null, answeredAt = "2026-08-30T08:03:00Z", source = "NOTIFICATION", minutes = 10,
            ),
        )
        val archivedPracticeId = fixture.database.practiceDao().insert(
            practiceEntity(name = "Old practice", archived = true, archivedAt = "2026-06-01"),
        )
        fixture.database.entryDao().insert(
            EntryEntity(
                practiceId = archivedPracticeId, date = "2026-05-30", slotId = 0, status = "MISSED",
                value = null, answeredAt = "2026-05-30T20:05:00Z", source = "SWEEP",
            ),
        )

        val json = fixture.exporter.serialize(fixture.exporter.buildBackup())

        fixture.database.practiceDao().deleteAll()
        assertTrue("wipe must actually clear the dataset", fixture.database.practiceDao().findAllSnapshot().isEmpty())

        fixture.importer.replaceAll(fixture.importer.parseAndValidate(json))

        val restored = fixture.database.practiceDao().findAllSnapshot()
        assertEquals(2, restored.size)
        val restoredActive = restored.single { it.name == "Meditate" }
        val restoredArchived = restored.single { it.name == "Old practice" }
        assertFalse(restoredActive.archived)
        assertTrue(restoredArchived.archived)
        assertEquals("2026-06-01", restoredArchived.archivedAt)

        val restoredSlot = fixture.database.reminderSlotDao().findByPracticeId(restoredActive.id).single()
        assertEquals(SLOT_MINUTE_OF_DAY, restoredSlot.minuteOfDay)
        val restoredEntry = fixture.database.entryDao().findByPracticeId(restoredActive.id).single()
        assertEquals(
            "the entry's slotId must follow the SAME remap the slot itself got, not the old id",
            restoredSlot.id,
            restoredEntry.slotId,
        )
        assertEquals("COMPLETED", restoredEntry.status)
        assertEquals(10, restoredEntry.minutes)

        val restoredArchivedEntry = fixture.database.entryDao().findByPracticeId(restoredArchived.id).single()
        assertEquals("MISSED", restoredArchivedEntry.status)
        assertEquals(
            "archived history predates the archive and must survive with no slot",
            0L,
            restoredArchivedEntry.slotId,
        )
    }

    @Test
    fun importDoesNotArmAReminderForASlotAlreadyCompletedToday() = runBlocking {
        val practiceId = fixture.database.practiceDao().insert(practiceEntity(name = "Meditate"))
        val slotId = fixture.database.reminderSlotDao().insert(
            ReminderSlotEntity(practiceId = practiceId, minuteOfDay = PAST_SLOT_MINUTE_OF_DAY, enabled = true),
        )
        fixture.database.entryDao().insert(
            EntryEntity(
                practiceId = practiceId, date = FIXTURE_TODAY, slotId = slotId, status = "COMPLETED",
                value = null, answeredAt = "${FIXTURE_TODAY}T07:03:00Z", source = "NOTIFICATION",
            ),
        )

        val json = fixture.exporter.serialize(fixture.exporter.buildBackup())
        fixture.database.practiceDao().deleteAll()

        fixture.importer.replaceAll(fixture.importer.parseAndValidate(json))

        val restored = fixture.database.practiceDao().findAllSnapshot().single()
        val restoredSlot = fixture.database.reminderSlotDao().findByPracticeId(restored.id).single()
        val todaysOccurrences = fixture.database.reminderOccurrenceDao()
            .findByPracticeId(restored.id)
            .filter { it.scheduledDate == FIXTURE_TODAY }
        assertTrue(
            "an already-completed slot must not be re-armed by an import, got $todaysOccurrences",
            todaysOccurrences.isEmpty(),
        )
        verify(exactly = 0) { fixture.alarmScheduler.schedule(any(), pastReminderInstantMillis()) }

        val restoredEntry = fixture.database.entryDao().findByPracticeAndDate(restored.id, FIXTURE_TODAY).single()
        assertEquals("COMPLETED", restoredEntry.status)
        assertEquals(restoredSlot.id, restoredEntry.slotId)

        // Only today was answered.
        assertTrue(
            "future dates must still be planned",
            fixture.database.reminderOccurrenceDao()
                .findByPracticeId(restored.id)
                .any { it.scheduledDate > FIXTURE_TODAY && it.state == "ARMED" },
        )
    }

    @Test
    fun malformedFileIsRejectedAndTheExistingDatasetIsUnchanged() = runBlocking {
        val practiceId = fixture.database.practiceDao().insert(practiceEntity(name = "Meditate"))
        val before = fixture.database.practiceDao().findAllSnapshot()

        assertTrue(
            "parseAndValidate must throw, not silently succeed",
            runCatching { fixture.importer.parseAndValidate("not a valid backup file") }.isFailure,
        )

        assertEquals(
            "rejecting a malformed file must not touch the existing dataset",
            before,
            fixture.database.practiceDao().findAllSnapshot(),
        )
    }

    @Test
    fun newerFormatVersionIsRejectedAndTheExistingDatasetIsUnchanged() = runBlocking {
        val practiceId = fixture.database.practiceDao().insert(practiceEntity(name = "Meditate"))
        val before = fixture.database.practiceDao().findAllSnapshot()
        val tooNew = fixture.exporter.buildBackup().copy(formatVersion = CURRENT_BACKUP_FORMAT_VERSION + 1)
        val json = fixture.exporter.serialize(tooNew)

        assertTrue(
            "a too-new formatVersion must throw, not import partially",
            runCatching { fixture.importer.parseAndValidate(json) }.isFailure,
        )

        assertEquals(before, fixture.database.practiceDao().findAllSnapshot())
    }
}
