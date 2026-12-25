package hu.repassylaszlo.tawa.desktop

import hu.repassylaszlo.tawa.core.data.inTransaction
import hu.repassylaszlo.tawa.reminding.IntervalGong
import hu.repassylaszlo.tawa.reminding.SetupChoices
import hu.repassylaszlo.tawa.reminding.SittingSetup
import hu.repassylaszlo.tawa.reminding.SittingSetups
import hu.repassylaszlo.tawa.reminding.SittingText
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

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
    fun `the settings are in the backup, but not what is about the device`() = runBlocking {
        val morning = SetupChoices(minutes = 20, practiceMinutes = 5, dedication = true)
        val json = TestApp(folder.newFolder(), now = LocalTime.NOON).use { app ->
            app.graph.sittingSettings.setWording(SittingText.OPENING, "Om")
            app.graph.sittingSettings.change(null, SetupChoices(opening = true, isHeardOnPc = false))
            app.graph.sittingSettings.change("a", morning)
            app.graph.settings.setTheme(ThemeChoice.DARK)
            app.graph.settings.setPaused(true)
            app.graph.settings.choices.first { it.paused && it.theme == ThemeChoice.DARK }
            app.graph.exporter.serialize(app.graph.exporter.buildBackup())
        }
        assertTrue("onboarding" !in json && "paused" !in json, json)
        TestApp(folder.newFolder(), now = LocalTime.NOON).use { app ->
            // Never touched there, so it goes back to its default here.
            app.graph.sittingSettings.change(null, SetupChoices(intervalGong = IntervalGong.HALFWAY))
            app.graph.importer.replaceAll(app.graph.importer.parseAndValidate(json))

            val sittings = app.graph.sittingSettings
            assertEquals(mapOf(SittingText.OPENING to "Om"), sittings.wordings.first())
            val general = SittingSetup(opening = true, isHeardOnPc = false)
            assertEquals(SittingSetups(general, mapOf("a" to morning)), sittings.setups.first())
            assertEquals(false, app.graph.settings.choices.first { it.theme == ThemeChoice.DARK }.paused)
        }
    }

    @Test
    fun `a backup without settings, or with unknown ones, leaves those here alone`() = runBlocking {
        val old = """{"format": "tawa.backup", "formatVersion": 1, "exportedAt": "2026-09-01T08:00:00Z",
            "exportedAtZone": "Europe/Budapest", "practices": []"""
        val odd = """$old, "settings": {"sitting_preparation_seconds": 20, "sitting_interval_gong": 5,
            "sitting_text_opening": [1]}}"""
        // From a version that was never released.
        val sets = """$old, "settings": {"sitting_sets": "[{\"name\": \"Morning\", \"minutes\": 20}]"}}"""
        TestApp(folder.newFolder(), now = LocalTime.NOON).use { app ->
            app.graph.sittingSettings.change(null, SetupChoices(intervalGong = IntervalGong.HALFWAY))
            app.graph.sittingSettings.change("a", SetupChoices(minutes = 20))
            val setups = app.graph.sittingSettings.setups.first()
            for (json in listOf("$old}", odd)) {
                app.graph.importer.replaceAll(app.graph.importer.parseAndValidate(json))
                assertEquals(setups, app.graph.sittingSettings.setups.first())
            }
            app.graph.importer.replaceAll(app.graph.importer.parseAndValidate(sets))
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
