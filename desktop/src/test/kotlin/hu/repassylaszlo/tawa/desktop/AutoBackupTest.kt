package hu.repassylaszlo.tawa.desktop

import hu.repassylaszlo.tawa.domain.plusDays
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalTime
import org.junit.Rule
import org.junit.rules.TemporaryFolder

class AutoBackupTest {
    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var app: TestApp
    private lateinit var target: File

    private val backups get() = target.list().orEmpty().sorted()

    @BeforeTest
    fun start() {
        app = TestApp(folder.newFolder(), now = NOON)
        target = folder.newFolder()
    }

    @AfterTest
    fun stop() = app.close()

    private suspend fun state() = app.graph.autoBackup.state.first()

    private suspend fun saveAfter(days: Long) {
        app.time.date = app.time.date.plusDays(days)
        app.graph.autoBackup.saveIfDue()
    }

    @Test
    fun `a chosen folder is saved into at once and once a week, until it is turned off`() = runBlocking {
        app.addPractice("Shiné")

        app.graph.autoBackup.choose(target.path)
        assertEquals(listOf("tawa-backup-20261223-120000.json"), backups)
        assertEquals(TODAY, state().savedOn)
        val saved = app.graph.importer.parseAndValidate(target.resolve(backups.single()).readText())
        assertEquals(listOf("Shiné"), saved.practices.map { it.name })

        saveAfter(days = 6)
        assertEquals(1, backups.size)
        saveAfter(days = 1)
        assertEquals(2, backups.size)

        app.graph.autoBackup.turnOff()
        saveAfter(days = 30)
        assertEquals(2, backups.size)
        assertEquals(null, state().folderName)
    }

    @Test
    fun `the last five are kept, and nothing else in the folder is touched`() = runBlocking {
        app.addPractice("Shiné")
        val own = listOf("tawa-backup-20200101-120000.json", "letter.txt")
        own.forEach { target.resolve(it).writeText("mine") }
        app.graph.autoBackup.choose(target.path)
        repeat(6) { saveAfter(days = 7) }

        assertEquals(7, backups.size)
        assertTrue(backups.containsAll(own))
        assertFalse("tawa-backup-20261223-120000.json" in backups)
    }

    @Test
    fun `a failure is shown and tried again an hour later`() = runBlocking {
        app.addPractice("Shiné")
        target.delete()
        target.writeText("not a folder")
        app.graph.autoBackup.choose(target.path)
        assertTrue(state().failed)

        target.delete()
        app.graph.autoBackup.saveIfDue()
        assertTrue(state().failed)
        app.time.time = LocalTime(13, 0)
        app.graph.autoBackup.saveIfDue()
        assertFalse(state().failed)
        assertEquals(1, backups.size)
    }

    @Test
    fun `it is on from the start, into the standard folder`() = runBlocking {
        app.addPractice("Shiné")
        val standard = File(app.parts.backupPlaces.standard)
        app.graph.autoBackup.saveIfDue()
        assertEquals(standard.path, state().folderName)
        assertEquals(1, standard.list().orEmpty().size)

        app.graph.autoBackup.turnOff()
        saveAfter(days = 30)
        assertEquals(1, standard.list().orEmpty().size)
        assertEquals(null, state().folderName)
    }

    @Test
    fun `an app without practices saves nothing`() = runBlocking {
        app.graph.autoBackup.choose(target.path)
        assertEquals(emptyList(), backups)
        assertFalse(state().failed)
    }
}
