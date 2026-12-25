package hu.repassylaszlo.tawa.desktop

import hu.repassylaszlo.tawa.core.data.inTransaction
import hu.repassylaszlo.tawa.reminding.IntervalGong
import hu.repassylaszlo.tawa.reminding.SittingSet
import hu.repassylaszlo.tawa.reminding.SittingText
import hu.repassylaszlo.tawa.reminding.SittingTextChoice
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
        val json = TestApp(folder.newFolder(), now = LocalTime.NOON).use { app ->
            app.graph.sittingSettings.setOwnText(SittingText.OPENING, "Om")
            app.graph.sittingSettings.setTextShown(SittingText.OPENING, true)
            app.graph.sittingSettings.saveSet(SittingSet("Morning", 20))
            app.graph.settings.setTheme(ThemeChoice.DARK)
            app.graph.settings.setSittingGong(false)
            app.graph.settings.setPaused(true)
            app.graph.settings.choices.first { it.paused && it.theme == ThemeChoice.DARK && !it.sittingGong }
            app.graph.exporter.serialize(app.graph.exporter.buildBackup())
        }
        assertTrue("onboarding" !in json && "paused" !in json, json)
        TestApp(folder.newFolder(), now = LocalTime.NOON).use { app ->
            // Never touched there, so it goes back to its default here.
            app.graph.sittingSettings.setIntervalGong(IntervalGong.HALFWAY)
            app.graph.importer.replaceAll(app.graph.importer.parseAndValidate(json))

            assertEquals(SittingTextChoice(true, "Om"), app.graph.sittingSettings.texts.first()[SittingText.OPENING])
            assertEquals(IntervalGong.OFF, app.graph.sittingSettings.intervalGong.first())
            assertEquals(listOf(SittingSet("Morning", 20)), app.graph.sittingSettings.sets.first())
            val choices = app.graph.settings.choices.first { it.theme == ThemeChoice.DARK }
            assertEquals(false to false, choices.sittingGong to choices.paused)
        }
    }

    @Test
    fun `a backup without settings, or with unknown ones, leaves those here alone`() = runBlocking {
        val old = """{"format": "tawa.backup", "formatVersion": 1, "exportedAt": "2026-09-01T08:00:00Z",
            "exportedAtZone": "Europe/Budapest", "practices": []"""
        val odd = """$old, "settings": {"sitting_preparation_seconds": 20, "sitting_interval_gong": 5,
            "sitting_text_opening": [1]}}"""
        TestApp(folder.newFolder(), now = LocalTime.NOON).use { app ->
            app.graph.sittingSettings.setIntervalGong(IntervalGong.HALFWAY)
            app.graph.sittingSettings.setTextShown(SittingText.OPENING, true)
            for (json in listOf("$old}", odd)) {
                app.graph.importer.replaceAll(app.graph.importer.parseAndValidate(json))
                assertEquals(IntervalGong.HALFWAY, app.graph.sittingSettings.intervalGong.first())
                assertEquals(SittingTextChoice(true), app.graph.sittingSettings.texts.first()[SittingText.OPENING])
            }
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
