package hu.repassylaszlo.tawa.desktop

import hu.repassylaszlo.tawa.core.data.entity.EntryEntity
import hu.repassylaszlo.tawa.domain.model.PracticeType
import hu.repassylaszlo.tawa.reminding.Sitting
import hu.repassylaszlo.tawa.tracking.TodayViewModel
import kotlinx.coroutines.flow.first
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** The sittings begun without choosing a practice. */
class OpenPracticeTest : SyncDevices() {
    /** One that has just run out, recorded as the app does it when it closes. */
    private suspend fun Device.sit(minutes: Int) {
        pass()
        val open = Sitting(endAt = 0, boot = 0, minutes, date = TODAY.toString(), startMinute = 540, isOpen = true)
        graph.sittingStore.setRunning(open)
        graph.recorder.settle()
        read()
    }

    private suspend fun Device.sat(practice: Long): List<EntryEntity> = app.entries(practice)

    @Test
    fun `the first open sitting adds a practice, and the later ones go to it whatever it is called`() = pair { one, _ ->
        one.add("Shiné")
        one.sit(10)
        val open = one.practices().last()
        assertEquals("Open practice", open.name)
        assertEquals(PracticeType.TIMED.name, open.practiceType)
        assertTrue(one.graph.repository.findSlotsFor(open.id).isEmpty())
        one.graph.database.practiceDao().update(open.copy(name = "Csend"))
        one.sit(20)
        assertEquals(2, one.practices().size)
        assertEquals(listOf(10, 20), one.sat(open.id).map { it.minutes })
        assertTrue(one.sat(one.practices().first().id).isEmpty())
        val free = one.graph.recorder.freePractices.first()
        assertEquals(listOf("Shiné") to "Csend", free.practices.map { it.name } to free.open?.name)
    }

    @Test
    fun `it comes back from the archive, and a deleted one is followed by a new one`() = pair { one, _ ->
        one.sit(10)
        val open = one.practices().single().id
        one.graph.repository.setArchived(open, true)
        one.sit(15)
        assertEquals(false, one.practices().single().archived)
        assertEquals(2, one.sat(open).size)
        one.graph.repository.delete(open)
        one.sit(20)
        val next = one.practices().single().id
        assertNotEquals(open, next)
        assertEquals(listOf(20), one.sat(next).map { it.minutes })
    }

    @Test
    fun `two devices have one of it, with the sittings of both`() = pair { one, other ->
        one.sit(10)
        other.sit(20)
        meet(one, other)
        one.sit(5)
        meet(one, other)
        listOf(one, other).forEach { device ->
            val open = device.practices().single()
            assertEquals(listOf(5, 10, 20), device.sat(open.id).mapNotNull { it.minutes }.sorted())
        }
        one.rename("Csend")
        meet(one, other)
        other.sit(30)
        assertEquals("Csend", other.practices().single().name)
    }

    @Test
    fun `it is not asked about every day`() = pair { one, _ ->
        one.sit(10)
        val today = one.graph.create(TodayViewModel::class, androidx.lifecycle.viewmodel.CreationExtras.Empty)
        assertTrue(today.uiState.first { it.hasNoPractice }.rows.isEmpty())
    }
}
