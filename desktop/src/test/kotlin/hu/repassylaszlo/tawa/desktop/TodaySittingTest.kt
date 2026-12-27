package hu.repassylaszlo.tawa.desktop

import androidx.lifecycle.ViewModelProvider
import hu.repassylaszlo.tawa.core.ui.appViewModels
import hu.repassylaszlo.tawa.domain.model.EntryStatus
import hu.repassylaszlo.tawa.tracking.TodayViewModel
import hu.repassylaszlo.tawa.tracking.canBeginSitting
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.datetime.LocalTime
import org.junit.Rule
import org.junit.rules.TemporaryFolder

class TodaySittingTest {
    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var app: TestApp

    @BeforeTest
    fun start() {
        app = TestApp(folder.root, now = LocalTime(6, 40))
    }

    @AfterTest
    fun stop() = app.close()

    @Test
    fun `a begin on a passed timed time of today starts its sitting`() = runBlocking {
        app.addPractice("Zazen", LocalTime(6, 45), LocalTime(20, 0), goal = 2)
        app.tick()
        app.tick(LocalTime(6, 46))
        // The Reminders screen's view model is cleared before the database closes.
        val windows = appViewModels()
        try {
            val today = ViewModelProvider.create(windows, app.graph)[TodayViewModel::class]
            val row = withTimeout(10.seconds) { today.uiState.first { it.rows.isNotEmpty() }.rows.single() }
            val slot = row.slots.single { it.minuteOfDay == 6 * 60 + 45 }
            assertNotNull(slot.occurrenceId)

            today.startSitting(row.practiceId, row.practiceName, slot)

            withTimeout(10.seconds) { while (app.graph.sittingStore.running.value == null) delay(20) }
            assertEquals("Zazen", app.graph.sittingStore.running.value?.name)
        } finally {
            windows.viewModelStore.clear()
        }
    }

    @Test
    fun `a sitting begun on a timed time with no occurrence records that time as done when it ends`() = runBlocking {
        val id = app.addPractice("Zazen", LocalTime(6, 45), LocalTime(20, 0), goal = 2)
        app.time.time = LocalTime(6, 46)
        val windows = appViewModels()
        try {
            val today = ViewModelProvider.create(windows, app.graph)[TodayViewModel::class]
            val row = withTimeout(10.seconds) { today.uiState.first { it.rows.isNotEmpty() }.rows.single() }
            val slot = row.slots.single { it.minuteOfDay == 6 * 60 + 45 }
            assertNull(slot.occurrenceId)

            today.startSitting(row.practiceId, row.practiceName, slot)
            val running = withTimeout(10.seconds) {
                app.graph.sittingStore.running.first { it != null }!!
            }
            // The sitting is over: its end records it.
            app.graph.sittingStore.setRunning(running.copy(endAt = 0))
            app.graph.recorder.settle()

            val entry = app.entries(id).single { it.slotId == slot.slotId }
            assertEquals("COMPLETED", entry.status)
        } finally {
            windows.viewModelStore.clear()
        }
    }

    @Test
    fun `a begin on a passed timed time of today with no occurrence starts its sitting`() = runBlocking {
        app.addPractice("Zazen", LocalTime(6, 45), LocalTime(20, 0), goal = 2)
        // No tick: nothing has planned an occurrence for the time, which has passed by now.
        app.time.time = LocalTime(6, 46)
        assertEquals(emptyList(), app.graph.database.reminderOccurrenceDao().findUnresolved())
        val windows = appViewModels()
        try {
            val today = ViewModelProvider.create(windows, app.graph)[TodayViewModel::class]
            val row = withTimeout(10.seconds) { today.uiState.first { it.rows.isNotEmpty() }.rows.single() }
            val slot = row.slots.single { it.minuteOfDay == 6 * 60 + 45 }
            assertNull(slot.occurrenceId)
            assertEquals(EntryStatus.UNKNOWN, slot.status)
            assertTrue(slot.canBeginSitting(row.goal.type, isPastDay = false))

            today.startSitting(row.practiceId, row.practiceName, slot)

            withTimeout(10.seconds) { while (app.graph.sittingStore.running.value == null) delay(20) }
            assertEquals("Zazen", app.graph.sittingStore.running.value?.name)
        } finally {
            windows.viewModelStore.clear()
        }
    }
}
