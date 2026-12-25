package hu.repassylaszlo.tawa.desktop

import hu.repassylaszlo.tawa.reminding.Sitting
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What former versions left of the sittings begun without choosing a practice. */
class OpenPracticeTest : SyncDevices() {
    /** One that ran out while the app was being updated. */
    private suspend fun Device.sit(minutes: Int) {
        pass()
        val open = Sitting(endAt = 0, boot = 0, minutes, date = TODAY.toString(), startMinute = 540, isOpen = true)
        graph.sittingStore.setRunning(open)
        graph.recorder.settle()
    }

    private suspend fun Device.minutesOf(practice: Long) = app.entries(practice).map { it.minutes }

    @Test
    fun `the practice they were recorded with stays, and gets the last one whatever it is called`() = pair { one, _ ->
        one.add("Shiné")
        one.add("Open practice")
        val (other, open) = one.practices().sortedBy { it.name != "Shiné" }
        one.sit(10)
        one.graph.database.practiceDao().update(open.copy(name = "Csend"))
        one.sit(20)
        assertEquals(listOf(10, 20), one.minutesOf(open.id))
        assertEquals(emptyList(), one.minutesOf(other.id))
        assertEquals(2, one.practices().size)
    }

    @Test
    fun `without that practice the sitting waits for an answer, and no practice is made`() = pair { one, _ ->
        one.add("Shiné")
        one.add("Tonglen")
        one.sit(15)
        assertEquals(listOf(15), one.graph.sittingStore.unassigned.value.map { it.minutes })
        assertEquals(2, one.practices().size)
        val chosen = one.practices().first().id
        one.graph.recorder.assign(chosen)
        assertEquals(listOf(15), one.minutesOf(chosen))
        assertTrue(one.graph.sittingStore.unassigned.value.isEmpty())
    }
}
