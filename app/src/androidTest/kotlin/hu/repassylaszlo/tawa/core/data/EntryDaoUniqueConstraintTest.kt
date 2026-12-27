package hu.repassylaszlo.tawa.core.data

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room3.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import hu.repassylaszlo.tawa.core.data.entity.EntryEntity
import hu.repassylaszlo.tawa.core.data.entity.PracticeEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** `UNIQUE(practiceId, date, slotId)` rejects a second `slotId = 0` row for the same practice and date. */
@RunWith(AndroidJUnit4::class)
class EntryDaoUniqueConstraintTest {
    private lateinit var database: AppDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
    }

    @After
    fun tearDown() = database.close()

    @Test
    fun duplicateSlotZeroRowForSamePracticeAndDateIsRejected() = runBlocking {
        val practiceId = database.practiceDao().insert(
            PracticeEntity(
                name = "Drink water",
                colorArgb = 0,
                notes = null,
                archivedAt = null,
                createdAt = "2026-01-01T00:00:00Z",
            ),
        )
        val firstEntry = EntryEntity(
            practiceId = practiceId,
            date = "2026-09-01",
            slotId = 0,
            status = "COMPLETED",
            value = null,
            answeredAt = "2026-09-01T08:00:00Z",
            source = "IN_APP",
        )
        database.entryDao().insert(firstEntry)

        var rejected = false
        try {
            database.entryDao().insert(firstEntry.copy(status = "MISSED"))
        } catch (expected: SQLiteConstraintException) {
            rejected = true
        }

        assertTrue("Expected UNIQUE(practiceId, date, slotId) to reject the duplicate row", rejected)
        assertTrue(database.entryDao().findByPracticeAndDate(practiceId, "2026-09-01").size == 1)
    }

    @Test
    fun upsertReplacesTheConflictingRowInsteadOfDuplicatingIt() = runBlocking {
        val practiceId = database.practiceDao().insert(
            PracticeEntity(
                name = "Drink water",
                colorArgb = 0,
                notes = null,
                archivedAt = null,
                createdAt = "2026-01-01T00:00:00Z",
            ),
        )
        val entry = EntryEntity(
            practiceId = practiceId,
            date = "2026-09-01",
            slotId = 0,
            status = "MISSED",
            value = null,
            answeredAt = "2026-09-01T08:00:00Z",
            source = "SWEEP",
        )
        database.entryDao().insert(entry)

        database.entryDao().upsert(entry.copy(status = "COMPLETED", source = "IN_APP"))

        val rows = database.entryDao().findByPracticeAndDate(practiceId, "2026-09-01")
        assertTrue(rows.size == 1)
        assertTrue(rows.single().status == "COMPLETED")
    }
}
