package hu.repassylaszlo.tawa.desktop

import java.time.LocalTime
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.rules.TemporaryFolder

private val NOON: LocalTime = LocalTime.NOON
private val ONE: LocalTime = LocalTime.of(13, 0)

class ReminderLoopTest {
    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var app: TestApp

    @BeforeTest
    fun start() {
        app = TestApp(folder.root, now = LocalTime.of(11, 0))
    }

    @AfterTest
    fun stop() = app.close()

    @Test
    fun `a reminder comes at its time, once`() = runBlocking {
        app.addPractice("Shiné", NOON)
        app.tick()
        app.tick(LocalTime.of(11, 59, 59))
        assertEquals(emptyList(), app.shown)

        app.tick(NOON)
        assertEquals(listOf("Shiné"), app.shown)

        app.graph.notices.cancel(app.graph.notices.shown.value.single().occurrenceId)
        app.tick(NOON.plusSeconds(10))
        assertEquals(emptyList(), app.shown)
    }

    @Test
    fun `two practices of the same minute both come`() = runBlocking {
        app.addPractice("Shiné", NOON)
        app.addPractice("Lhaktong", NOON)
        app.tick()
        app.tick(NOON)
        assertEquals(setOf("Shiné", "Lhaktong"), app.shown.toSet())
    }

    @Test
    fun `of those missed while the PC was asleep only the latest comes`() = runBlocking {
        app.addPractice("Shiné", NOON)
        app.addPractice("Lhaktong", ONE)
        app.tick()
        app.tick(LocalTime.of(13, 30))
        assertEquals(listOf("Lhaktong"), app.shown)

        app.tick(LocalTime.of(13, 31))
        assertEquals(listOf("Lhaktong"), app.shown)
    }

    @Test
    fun `those of yesterday do not come`() = runBlocking {
        app.addPractice("Shiné", LocalTime.of(22, 0))
        app.tick()
        app.time.date = TODAY.plusDays(1)
        app.tick(LocalTime.of(7, 0))
        assertEquals(emptyList(), app.shown)
    }

    @Test
    fun `when the PC is started in the morning, one missed not long before comes`() = runBlocking {
        app.addPractice("Shiné", LocalTime.of(7, 0))
        app.tick()
        app.time.date = TODAY.plusDays(1)
        app.tick(LocalTime.of(7, 30))
        assertEquals(listOf("Shiné"), app.shown)
    }

    @Test
    fun `while paused nothing comes, not even afterwards`() = runBlocking {
        app.addPractice("Shiné", NOON)
        app.tick()
        app.tick(NOON, paused = true)
        app.tick(NOON.plusMinutes(1))
        assertEquals(emptyList(), app.shown)
    }

    @Test
    fun `what comes during a presentation waits for its end`() = runBlocking {
        app.addPractice("Shiné", NOON)
        app.tick()
        app.tick(NOON, presenting = true)
        assertEquals(emptyList(), app.shown)

        app.tick(NOON.plusMinutes(20))
        assertEquals(listOf("Shiné"), app.shown)
    }

    @Test
    fun `a reached goal silences the rest of the day`() = runBlocking {
        val id = app.addPractice("Mantra", NOON, ONE, type = "COUNT")
        app.tick()
        app.tick(NOON)
        app.graph.answers.recordMalas(app.graph.notices.shown.value.single().occurrenceId, malas = 1)
        assertEquals(1, app.entries(id).single().value)

        app.tick(ONE)
        assertEquals(emptyList(), app.shown)
    }

    @Test
    fun `an answer takes the reminder down, and No is recorded`() = runBlocking {
        val id = app.addPractice("Shiné", NOON)
        app.tick()
        app.tick(NOON)
        app.graph.answers.decline(app.graph.notices.shown.value.single().occurrenceId)
        assertEquals("MISSED", app.entries(id).single().status)
        assertEquals(emptyList(), app.shown)
    }
}
