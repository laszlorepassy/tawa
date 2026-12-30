package hu.repassylaszlo.tawa.core.data

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import hu.repassylaszlo.tawa.core.data.entity.PracticeEntity
import hu.repassylaszlo.tawa.core.data.mapper.practiceTypeOf
import hu.repassylaszlo.tawa.domain.model.PracticeType
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Rule
import org.junit.rules.TemporaryFolder

/** The database with the SQLite the desktop app brings; the Android one is checked by `MigrationTest` of `:app`. */
class DesktopDatabaseTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val file: File get() = folder.root.resolve(AppDatabase.DATABASE_NAME)

    @Test
    fun `what was written is there when the file is opened again`() = runBlocking {
        val practice = PracticeEntity(
            name = "Shiné",
            colorArgb = 7,
            notes = null,
            archivedAt = null,
            createdAt = "2026-01-01T00:00:00Z",
        )
        val id = withDatabase { it.practiceDao().insert(practice) }

        assertEquals(practice.copy(id = id), withDatabase { it.practiceDao().findById(id) })
    }

    @Test
    fun `everything in a version 1 database survives`() = runBlocking {
        createVersion(1) { old ->
            old.execSQL(
                "INSERT INTO practices VALUES (4, 'Vajrasattva', 7, 'note', 0, NULL, '2026-01-01T00:00:00Z', 5, " +
                    "'COUNT', 3, 120)",
            )
            old.execSQL("INSERT INTO reminder_slots VALUES (9, 4, 480, 1)")
        }

        withDatabase { database ->
            val practice = requireNotNull(database.practiceDao().findById(4))
            assertEquals("note", practice.notes)
            assertEquals(120, practice.malaOffset)
            assertEquals(0, practice.looseMantras)
            assertNull(practice.mantraOrder)
            assertEquals(480, database.reminderSlotDao().findByPracticeId(4).single().minuteOfDay)
            assertEquals(listOf(4L), database.mantraDao().observePractices().first().map { it.id })
        }
    }

    @Test
    fun `everything in a version 2 database survives`() = runBlocking {
        createVersion(2) { old ->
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

        withDatabase { database ->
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
            assertEquals(emptyList(), database.syncDao().findItems())
        }
    }

    @Test
    fun `an untimed practice fits beside what a version 3 database has`() = runBlocking {
        createVersion(3) { old ->
            old.execSQL(
                "INSERT INTO practices (id, name, colorArgb, archived, createdAt, timerMinutes, practiceType, " +
                    "dailyGoal, malaOffset, looseMantras) " +
                    "VALUES (4, 'Shiné', 7, 0, '2026-01-01T00:00:00Z', 5, 'TIMED', 3, 0, 0)",
            )
        }
        val former = withDatabase { requireNotNull(it.practiceDao().findById(4)) }
        val yoga = former.copy(id = 0, name = "Yoga", practiceType = "UNTIMED")
        val id = withDatabase { it.practiceDao().insert(yoga) }

        assertEquals(listOf(former, yoga.copy(id = id)), withDatabase { it.practiceDao().findAllSnapshot() })
        assertEquals(PracticeType.UNTIMED, practiceTypeOf(yoga.practiceType))
    }

    @Test
    fun `a version 3 database keeps everything and has no mantra goal yet`() = runBlocking {
        createVersion(3) { old ->
            old.execSQL(
                "INSERT INTO practices (id, name, colorArgb, archived, createdAt, timerMinutes, practiceType, " +
                    "dailyGoal, malaOffset, looseMantras) " +
                    "VALUES (4, 'Vajrasattva', 7, 0, '2026-01-01T00:00:00Z', 5, 'COUNT', 3, 120, 12)",
            )
            old.execSQL("INSERT INTO reminder_slots VALUES (9, 4, 480, 1, NULL)")
        }

        withDatabase { database ->
            val practice = requireNotNull(database.practiceDao().findById(4))
            assertEquals(listOf(3, 120, 12), listOf(practice.dailyGoal, practice.malaOffset, practice.looseMantras))
            assertNull(practice.mantraGoal)
            assertEquals(480, database.reminderSlotDao().findByPracticeId(4).single().minuteOfDay)
            database.practiceDao().update(practice.copy(mantraGoal = 111_111))
            assertEquals(111_111, database.mantraDao().observePractices().first().single().mantraGoal)
        }
    }

    @Test
    fun `everything in a version 4 database survives`() = runBlocking {
        createVersion(4) { old ->
            old.execSQL(
                "INSERT INTO practices (id, name, colorArgb, archived, createdAt, timerMinutes, practiceType, " +
                    "dailyGoal, malaOffset, looseMantras, mantraGoal) " +
                    "VALUES (4, 'Vajrasattva', 7, 0, '2026-01-01T00:00:00Z', 5, 'COUNT', 3, 120, 12, 111111)",
            )
            old.execSQL("INSERT INTO reminder_slots VALUES (9, 4, 480, 1, NULL)")
        }

        withDatabase { database ->
            val practice = requireNotNull(database.practiceDao().findById(4))
            assertEquals(
                listOf(3, 120, 12, 111_111),
                listOf(practice.dailyGoal, practice.malaOffset, practice.looseMantras, practice.mantraGoal),
            )
            assertNull(practice.weeklyGoal)
            database.practiceDao().update(practice.copy(weeklyGoal = 3))
            assertEquals(3, database.practiceDao().findById(4)?.weeklyGoal)
            assertEquals(480, database.reminderSlotDao().findByPracticeId(4).single().minuteOfDay)
        }
    }

    /** Room 3 must compute the same identity hash as the exported schema, or the databases of users would not open. */
    @Test
    fun `a new database carries the identity hash of the exported version 5 schema`() = runBlocking {
        withDatabase { it.practiceDao().findById(0) }
        val exported = schemaOf(5).getValue("identityHash").jsonPrimitive.content

        val connection = BundledSQLiteDriver().open(file.absolutePath)
        val written = try {
            val statement = connection.prepare("SELECT identity_hash FROM room_master_table WHERE id = 42")
            try {
                statement.step()
                statement.getText(0)
            } finally {
                statement.close()
            }
        } finally {
            connection.close()
        }
        assertEquals(exported, written)
    }

    private suspend fun <T> withDatabase(block: suspend (AppDatabase) -> T): T {
        val database = AppDatabase.open(file)
        return try {
            block(database)
        } finally {
            database.close()
        }
    }

    /** The database part of the exported schema; the tests run in the folder of the module. */
    private fun schemaOf(version: Int): JsonObject {
        val schema = File("schemas/${AppDatabase::class.java.name}/$version.json").readText()
        return Json.parseToJsonElement(schema).jsonObject.getValue("database").jsonObject
    }

    private fun createVersion(version: Int, fill: (SQLiteConnection) -> Unit) {
        val content = schemaOf(version)
        val connection = BundledSQLiteDriver().open(file.absolutePath)
        try {
            content.objects("entities").forEach { table ->
                val name = table.getValue("tableName").jsonPrimitive.content
                (listOf(table) + table.objects("indices")).forEach {
                    connection.execSQL(it.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", name))
                }
            }
            content.getValue("setupQueries").jsonArray.forEach { connection.execSQL(it.jsonPrimitive.content) }
            connection.execSQL("PRAGMA user_version = $version")
            fill(connection)
        } finally {
            connection.close()
        }
    }

    private fun JsonObject.objects(key: String): List<JsonObject> = this[key]?.jsonArray.orEmpty().map { it.jsonObject }
}
