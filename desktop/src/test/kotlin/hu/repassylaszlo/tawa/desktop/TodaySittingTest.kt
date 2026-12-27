package hu.repassylaszlo.tawa.desktop

import androidx.lifecycle.ViewModelProvider
import hu.repassylaszlo.tawa.core.ui.appViewModels
import hu.repassylaszlo.tawa.tracking.TodayViewModel
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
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
}
