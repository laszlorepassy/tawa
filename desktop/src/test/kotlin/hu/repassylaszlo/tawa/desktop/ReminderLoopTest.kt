package hu.repassylaszlo.tawa.desktop

import hu.repassylaszlo.tawa.core.time.elapsedMillis
import hu.repassylaszlo.tawa.domain.plusDays
import hu.repassylaszlo.tawa.reminding.AfterYes
import hu.repassylaszlo.tawa.reminding.Sitting
import hu.repassylaszlo.tawa.reminding.SittingSlot
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.datetime.LocalTime
import org.junit.Rule
import org.junit.rules.TemporaryFolder

private val ONE: LocalTime = LocalTime(13, 0)

class ReminderLoopTest {
    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var app: TestApp

    @BeforeTest
    fun start() {
        app = TestApp(folder.root, now = LocalTime(11, 0))
    }

    @AfterTest
    fun stop() = app.close()

    @Test
    fun `a reminder comes at its time, once`() = runBlocking {
        app.addPractice("Shiné", NOON)
        app.tick()
        app.tick(LocalTime(11, 59, 59))
        assertEquals(emptyList(), app.shown)

        app.tick(NOON)
        assertEquals(listOf("Shiné"), app.shown)

        app.reminders.notices.cancel(app.reminders.notices.shown.value.single().occurrenceId)
        app.tick(LocalTime(12, 0, 10))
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
        app.tick(LocalTime(13, 30))
        assertEquals(listOf("Lhaktong"), app.shown)

        app.tick(LocalTime(13, 31))
        assertEquals(listOf("Lhaktong"), app.shown)
    }

    @Test
    fun `those of yesterday do not come`() = runBlocking {
        app.addPractice("Shiné", LocalTime(22, 0))
        app.tick()
        app.time.date = TODAY.plusDays(1)
        app.tick(LocalTime(7, 0))
        assertEquals(emptyList(), app.shown)
    }

    @Test
    fun `when the PC is started in the morning, one missed not long before comes`() = runBlocking {
        app.addPractice("Shiné", LocalTime(7, 0))
        app.tick()
        app.time.date = TODAY.plusDays(1)
        app.tick(LocalTime(7, 30))
        assertEquals(listOf("Shiné"), app.shown)
    }

    @Test
    fun `while paused nothing comes, not even afterwards`() = runBlocking {
        app.addPractice("Shiné", NOON)
        app.tick()
        app.tick(NOON, paused = true)
        app.tick(LocalTime(12, 1))
        assertEquals(emptyList(), app.shown)
    }

    @Test
    fun `what comes during a presentation waits for its end`() = runBlocking {
        app.addPractice("Shiné", NOON)
        app.tick()
        app.tick(NOON, presenting = true)
        assertEquals(emptyList(), app.shown)

        app.tick(LocalTime(12, 20))
        assertEquals(listOf("Shiné"), app.shown)
    }

    private fun sit(left: Long, slot: SittingSlot? = null) = Sitting(
        endAt = elapsedMillis() + left,
        boot = app.graph.sittingStore.boot,
        minutes = 60,
        date = TODAY.toString(),
        startMinute = 11 * 60 + 30,
        name = "Shiné",
        slot = slot,
    ).also(app.graph.sittingStore::setRunning)

    private suspend fun until(condition: suspend () -> Boolean) =
        withTimeout(10.seconds) { while (!condition()) delay(20) }

    @Test
    fun `what comes during a sitting waits for its end`() = runBlocking {
        app.addPractice("Shiné", NOON)
        app.tick()
        val sitting = sit(left = 60 * 60_000L)
        app.tick(NOON)
        app.tick(LocalTime(12, 1))
        assertEquals(emptyList(), app.shown)
        // It outlives the app.
        assertEquals(1, app.graph.sittingStore.waitingReminders.size)

        // Later than any other reminder may be.
        app.time.time = LocalTime(13, 45)
        app.graph.timer.stop(sitting.endAt)
        until {
            app.tick()
            app.shown.isNotEmpty()
        }
        assertEquals(listOf("Shiné"), app.shown)
        assertEquals(emptyList(), app.graph.sittingStore.waitingReminders)
    }

    @Test
    fun `what the sitting answered does not come after it`() = runBlocking {
        val id = app.addPractice("Shiné", NOON)
        app.tick()
        val slot = app.graph.repository.findSlotsFor(id).single().id
        sit(left = 2_000, SittingSlot(id, slot))
        app.tick(NOON)
        assertEquals(1, app.graph.sittingStore.waitingReminders.size)

        app.scope.launch { app.graph.followSittings() }
        until { app.graph.sittingStore.running.value == null }
        until {
            app.tick(LocalTime(12, 30))
            app.graph.sittingStore.waitingReminders.isEmpty()
        }
        app.tick(LocalTime(12, 31))
        assertEquals(emptyList(), app.shown)
        assertEquals(60, app.entries(id).single().minutes)
    }

    @Test
    fun `a reached goal silences the rest of the day`() = runBlocking {
        val id = app.addPractice("Mantra", NOON, ONE, type = "COUNT")
        app.tick()
        app.tick(NOON)
        app.reminders.answers.recordMalas(app.reminders.notices.shown.value.single().occurrenceId, malas = 1)
        assertEquals(1, app.entries(id).single().value)

        app.tick(ONE)
        assertEquals(emptyList(), app.shown)
    }

    @Test
    fun `a yes to an overdue timed reminder starts its sitting`() = runBlocking {
        app.addPractice("Shiné", NOON)
        app.tick()
        // Late, but not so late that it is not shown any more.
        app.tick(LocalTime(12, 10))
        val notice = app.reminders.notices.shown.value.single()
        DesktopState(app.reminders, app.scope, inTray = false).actions.onYes(notice)
        until { app.graph.sittingStore.running.value != null }
        assertEquals("Shiné", app.graph.sittingStore.running.value?.name)
        assertEquals(emptyList(), app.shown)
    }

    @Test
    fun `a yes whose reminder is gone starts no sitting and does not say it did`() = runBlocking {
        app.addPractice("Shiné", NOON)
        app.tick()
        app.tick(NOON)
        val notice = app.reminders.notices.shown.value.single()
        // Gone between the pop-up and the answer, before the loop looks again.
        app.graph.database.reminderOccurrenceDao().deleteById(notice.occurrenceId)

        assertEquals(AfterYes.NOT_STARTED, app.reminders.question.yes(notice))
        assertNull(app.graph.sittingStore.running.value)
    }

    @Test
    fun `an answer takes the reminder down, and No is recorded`() = runBlocking {
        val id = app.addPractice("Shiné", NOON)
        app.tick()
        app.tick(NOON)
        app.reminders.answers.decline(app.reminders.notices.shown.value.single().occurrenceId)
        assertEquals("MISSED", app.entries(id).single().status)
        assertEquals(emptyList(), app.shown)
    }
}
