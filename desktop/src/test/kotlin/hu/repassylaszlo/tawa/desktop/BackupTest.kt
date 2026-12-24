package hu.repassylaszlo.tawa.desktop

import hu.repassylaszlo.tawa.core.data.inTransaction
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.rules.TemporaryFolder

class BackupTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `a backup brings everything back, and its reminders come`() = runBlocking {
        val json = TestApp(folder.newFolder(), now = LocalTime.of(9, 0)).use { app ->
            app.addPractice("Mantra", LocalTime.of(10, 0), LocalTime.NOON, type = "COUNT", goal = 3)
            app.tick()
            app.tick(LocalTime.of(10, 0))
            app.graph.answers.recordMalas(app.graph.notices.shown.value.single().occurrenceId, malas = 1)
            app.graph.exporter.serialize(app.graph.exporter.buildBackup())
        }
        TestApp(folder.newFolder(), now = LocalTime.of(11, 0)).use { app ->
            app.addPractice("Old", LocalTime.NOON)
            app.graph.importer.replaceAll(app.graph.importer.parseAndValidate(json))

            val practice = app.graph.database.practiceDao().findAllSnapshot().single()
            assertEquals("Mantra", practice.name)
            assertEquals(1, app.entries(practice.id).single().value)
            app.tick(LocalTime.NOON)
            assertEquals(listOf("Mantra"), app.shown)
        }
    }

    @Test
    fun `only a backup with an untimed practice is refused by the apps from before those`() = runBlocking {
        val exporter = TestApp(folder.newFolder(), now = LocalTime.NOON)
        val json = exporter.use { app ->
            app.addPractice("Shiné", LocalTime.NOON)
            assertEquals(1, app.graph.exporter.buildBackup().formatVersion)
            val id = app.addPractice("Yoga", type = "UNTIMED")
            app.graph.entryWriter.addExtra(id, TODAY, minutes = null)
            val backup = app.graph.exporter.buildBackup()
            assertEquals(2, backup.formatVersion)
            app.graph.exporter.serialize(backup)
        }
        TestApp(folder.newFolder(), now = LocalTime.NOON).use { app ->
            app.graph.importer.replaceAll(app.graph.importer.parseAndValidate(json))
            val yoga = app.graph.database.practiceDao().findAllSnapshot().single { it.name == "Yoga" }
            assertEquals("UNTIMED", yoga.practiceType)
            assertEquals("COMPLETED", app.entries(yoga.id).single().status)
        }
    }

    @Test
    fun `a failed transaction leaves nothing, not even from one inside it`() = runBlocking {
        TestApp(folder.root, now = LocalTime.NOON).use { app ->
            assertFailsWith<IllegalStateException> {
                app.graph.database.inTransaction {
                    app.addPractice("Outer")
                    app.graph.database.inTransaction { app.addPractice("Inner") }
                    error("no")
                }
            }
            assertEquals(emptyList(), app.graph.database.practiceDao().findAllSnapshot())
        }
    }
}
