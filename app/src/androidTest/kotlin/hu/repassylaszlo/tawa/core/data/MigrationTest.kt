package hu.repassylaszlo.tawa.core.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

private const val NAME = "migration-test.db"

/** An update opens the database of an earlier version; Room itself refuses it if the tables are not as expected. */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @After
    fun tearDown() {
        context.deleteDatabase(NAME)
    }

    @Test
    fun everythingInAVersion1DatabaseSurvives() = runBlocking {
        createVersion(1).use { old ->
            old.execSQL(
                "INSERT INTO practices VALUES (4, 'Vajrasattva', 7, 'note', 0, NULL, '2026-01-01T00:00:00Z', 5, " +
                    "'COUNT', 3, 120)",
            )
            old.execSQL(
                "INSERT INTO practices VALUES (5, 'TAWA', 8, NULL, 0, NULL, '2026-01-01T00:00:00Z', 5, 'TIMED', 1, 0)",
            )
            old.execSQL("INSERT INTO reminder_slots VALUES (9, 4, 480, 1)")
            old.execSQL(
                "INSERT INTO entries (practiceId, date, slotId, status, value, answeredAt, source) " +
                    "VALUES (4, '2026-08-30', 9, 'COMPLETED', 2, '2026-08-30T08:03:00Z', 'NOTIFICATION')",
            )
        }

        val database = AppDatabase.open(context, NAME)
        try {
            val practice = requireNotNull(database.practiceDao().findById(4))
            assertEquals("Vajrasattva", practice.name)
            assertEquals("note", practice.notes)
            assertEquals(3, practice.dailyGoal)
            assertEquals(120, practice.malaOffset)
            assertEquals(0, practice.looseMantras)
            assertNull(practice.mantraOrder)
            assertEquals(2, database.practiceDao().findAllSnapshot().size)
            assertEquals(480, database.reminderSlotDao().findByPracticeId(4).single().minuteOfDay)
            assertEquals(5, database.reminderSlotDao().findSittingMinutes(4, slotId = 9))
            assertEquals(2, database.entryDao().findByPracticeId(4).single().value)
            assertEquals(listOf(4L), database.mantraDao().observePractices().first().map { it.id })
        } finally {
            database.close()
        }
    }

    @Test
    fun everythingInAVersion2DatabaseSurvives() = runBlocking {
        createVersion(2).use { old ->
            old.execSQL(
                "INSERT INTO practices (id, name, colorArgb, archived, createdAt, timerMinutes, practiceType, " +
                    "dailyGoal, malaOffset, looseMantras) " +
                    "VALUES (4, 'Vajrasattva', 7, 0, '2026-01-01T00:00:00Z', 5, 'COUNT', 3, 120, 12)",
            )
            old.execSQL("INSERT INTO reminder_slots VALUES (9, 4, 480, 1, NULL)")
            val columns = "practiceId, date, slotId, status, value, answeredAt, source, minutes, minuteOfDay"
            listOf(
                "4, '2026-12-01', 9, 'COMPLETED', 2, '2026-12-01T08:03:00Z', 'NOTIFICATION', NULL, 480",
                "4, '2026-12-01', -1, 'COMPLETED', 1, '2026-12-01T09:10:00Z', 'IN_APP', NULL, NULL",
                "4, '2026-12-01', -2, 'COMPLETED', 5, '2026-12-01T10:20:00Z', 'IN_APP', NULL, NULL",
                "4, '2026-12-02', -1, 'COMPLETED', 3, '2026-12-02T10:20:00Z', 'IN_APP', NULL, NULL",
                "4, '2026-12-02', -2, 'COMPLETED', NULL, '2026-12-02T11:20:00Z', 'IN_APP', 10, 680",
            ).forEach { old.execSQL("INSERT INTO entries ($columns) VALUES ($it)") }
        }

        val database = AppDatabase.open(context, NAME)
        try {
            assertEquals(12, database.practiceDao().findById(4)?.looseMantras)
            assertEquals(
                setOf(
                    // One row for the malas of a day, and only the day in them.
                    listOf("2026-12-01", 9L, 2, "2026-12-01T00:00:00Z", null),
                    listOf("2026-12-01", -1L, 6, "2026-12-01T00:00:00Z", null),
                    listOf("2026-12-02", -1L, 3, "2026-12-02T00:00:00Z", null),
                    listOf("2026-12-02", -2L, null, "2026-12-02T11:20:00Z", 680),
                ),
                database.entryDao().findByPracticeId(4)
                    .map { listOf(it.date, it.slotId, it.value, it.answeredAt, it.minuteOfDay) }.toSet(),
            )
            assertEquals(emptyList<Any>(), database.syncDao().findItems())
        } finally {
            database.close()
        }
    }

    @Test
    fun aVersion3DatabaseKeepsEverythingAndHasNoMantraGoalYet() = runBlocking {
        createVersion(3).use { old ->
            old.execSQL(
                "INSERT INTO practices (id, name, colorArgb, archived, createdAt, timerMinutes, practiceType, " +
                    "dailyGoal, malaOffset, looseMantras) " +
                    "VALUES (4, 'Vajrasattva', 7, 0, '2026-01-01T00:00:00Z', 5, 'COUNT', 3, 120, 12)",
            )
        }

        val database = AppDatabase.open(context, NAME)
        try {
            val practice = requireNotNull(database.practiceDao().findById(4))
            assertEquals(listOf(3, 120, 12), listOf(practice.dailyGoal, practice.malaOffset, practice.looseMantras))
            assertNull(practice.mantraGoal)
        } finally {
            database.close()
        }
    }

    /** From the exported schema, which is in the assets of the tests. */
    private fun createVersion(version: Int): SQLiteDatabase {
        val assets = InstrumentationRegistry.getInstrumentation().context.assets
        val schema = assets.open("${AppDatabase::class.java.name}/$version.json").bufferedReader().use { it.readText() }
        val content = JSONObject(schema).getJSONObject("database")
        context.deleteDatabase(NAME)
        val database = context.openOrCreateDatabase(NAME, Context.MODE_PRIVATE, null)
        content.getJSONArray("entities").objects().forEach { table ->
            val name = table.getString("tableName")
            val indices = table.optJSONArray("indices")?.objects().orEmpty()
            (listOf(table) + indices).forEach {
                database.execSQL(it.getString("createSql").replace("\${TABLE_NAME}", name))
            }
        }
        content.getJSONArray("setupQueries").let { queries ->
            repeat(queries.length()) { database.execSQL(queries.getString(it)) }
        }
        database.version = version
        return database
    }

    private fun JSONArray.objects(): List<JSONObject> = List(length(), ::getJSONObject)
}
