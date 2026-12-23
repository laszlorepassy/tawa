package hu.repassylaszlo.tawa.core.data

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import hu.repassylaszlo.tawa.core.data.entity.PracticeEntity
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
        createVersion1 { old ->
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

    private suspend fun <T> withDatabase(block: suspend (AppDatabase) -> T): T {
        val database = AppDatabase.open(file)
        return try {
            block(database)
        } finally {
            database.close()
        }
    }

    /** From the exported schema; the tests run in the folder of the module. */
    private fun createVersion1(fill: (SQLiteConnection) -> Unit) {
        val schema = File("schemas/${AppDatabase::class.java.name}/1.json").readText()
        val content = Json.parseToJsonElement(schema).jsonObject.getValue("database").jsonObject
        val connection = BundledSQLiteDriver().open(file.absolutePath)
        try {
            content.objects("entities").forEach { table ->
                val name = table.getValue("tableName").jsonPrimitive.content
                (listOf(table) + table.objects("indices")).forEach {
                    connection.execSQL(it.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", name))
                }
            }
            content.getValue("setupQueries").jsonArray.forEach { connection.execSQL(it.jsonPrimitive.content) }
            connection.execSQL("PRAGMA user_version = 1")
            fill(connection)
        } finally {
            connection.close()
        }
    }

    private fun JsonObject.objects(key: String): List<JsonObject> = this[key]?.jsonArray.orEmpty().map { it.jsonObject }
}
