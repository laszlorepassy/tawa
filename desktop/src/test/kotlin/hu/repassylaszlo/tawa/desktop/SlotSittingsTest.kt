package hu.repassylaszlo.tawa.desktop

import hu.repassylaszlo.tawa.reminding.OPEN_SETUP_KEY
import hu.repassylaszlo.tawa.reminding.SetupChoices
import hu.repassylaszlo.tawa.reminding.Sitting
import hu.repassylaszlo.tawa.reminding.SittingSlot
import hu.repassylaszlo.tawa.reminding.SittingViewModel
import hu.repassylaszlo.tawa.reminding.setupKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals

/** How long a sitting is, and with what, after its practice was set up on the timer. */
class SlotSittingsTest {
    @get:Rule
    val folder = TemporaryFolder()

    private suspend fun TestApp.key(id: Long) = checkNotNull(graph.repository.findById(id)).setupKey

    @Test
    fun `the length of the reminder time wins over that of the timer, and a later one of the practice too`() =
        runBlocking {
            TestApp(folder.newFolder(), now = LocalTime.NOON).use { app ->
                val id = app.addPractice("Shiné", LocalTime.of(8, 0), LocalTime.of(9, 0))
                val (first, second) = app.graph.repository.findSlotsFor(id)
                val slots = app.graph.database.reminderSlotDao()
                slots.update(slots.findByPracticeId(id).first { it.id == first.id }.copy(timerMinutes = 30))
                app.graph.sittingSettings
                    .change(app.key(id), SetupChoices(minutes = 20, practiceMinutes = 5, dedication = true))
                suspend fun plan(slot: Long) = checkNotNull(app.graph.slotSittings.plan(SittingSlot(id, slot)))

                assertEquals(listOf(30, 20), listOf(first.id, second.id).map { plan(it).minutes })
                assertEquals(true, plan(first.id).setup?.dedication)
                val practices = app.graph.database.practiceDao()
                practices.update(practices.findById(id)!!.copy(timerMinutes = 45, name = "Csend"))
                assertEquals(listOf(30, 45), listOf(first.id, second.id).map { plan(it).minutes })
                assertEquals(true to "Csend", plan(second.id).let { it.setup?.dedication to it.name })
            }
        }

    @Test
    fun `the open practice keeps its setup when it is made, and in a backup`() = runBlocking {
        val json = TestApp(folder.newFolder(), now = LocalTime.NOON).use { app ->
            app.graph.sittingSettings
                .change(OPEN_SETUP_KEY, SetupChoices(minutes = 25, practiceMinutes = 5, opening = true))
            app.graph.sittingStore
                .setRunning(Sitting(endAt = 0, boot = 0, 25, date = "$TODAY", startMinute = 540, isOpen = true))
            app.graph.recorder.settle()
            val open = app.graph.database.practiceDao().findAllSnapshot().single()
            val plan = app.graph.slotSittings.plan(SittingSlot(open.id, null))
            assertEquals(25 to true, plan?.minutes to plan?.setup?.opening)
            app.graph.exporter.serialize(app.graph.exporter.buildBackup())
        }
        TestApp(folder.newFolder(), now = LocalTime.NOON).use { app ->
            app.addPractice("Other")
            app.graph.importer.replaceAll(app.graph.importer.parseAndValidate(json))
            val timer = app.graph.create(SittingViewModel::class, androidx.lifecycle.viewmodel.CreationExtras.Empty)
            assertEquals(25, timer.choice.first { it.open != null }.minutes)
        }
    }
}
