package hu.repassylaszlo.tawa.desktop

import hu.repassylaszlo.tawa.tracking.InAppEntryStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.datetime.LocalTime

class UntimedSyncTest : SyncDevices() {
    @Test
    fun `an untimed practice and what was done of it reach the other`() = pair { phone, pc ->
        phone.add("Yoga", LocalTime(8, 0), type = "UNTIMED")
        val practice = phone.practices().single().id
        val slot = phone.graph.repository.findSlotsFor(practice).single().id
        phone.graph.entryWriter.answerInApp(practice, TODAY, slot, InAppEntryStatus.COMPLETED)
        meet(phone, pc)
        assertEquals("UNTIMED", pc.practices().single().practiceType)
        assertEquals("COMPLETED", pc.app.entries(pc.practices().single().id).single().status)
        assertEquals(phone.dump(), pc.dump())
    }

    @Test
    fun `the default practice that each device adds is one, and stays renamed`() = pair { phone, pc ->
        for (device in listOf(phone, pc)) device.addDefault()
        meet(phone, pc)
        assertEquals(listOf(1, 1), listOf(phone, pc).map { it.practices().size })
        phone.rename("Taichi")
        meet(phone, pc)
        assertEquals(listOf("Taichi", "Taichi"), listOf(phone, pc).flatMap { it.practices() }.map { it.name })
        assertEquals(phone.dump(), pc.dump())
    }

    @Test
    fun `the default practice is added once, and not to those who have it or deleted it`() = group(3) { (a, b, c) ->
        a.addDefault()
        meet(a, b)
        // b got it from a before it could add its own.
        b.addDefault()
        assertEquals(1, b.practices().size)
        a.graph.repository.delete(a.practices().single().id)
        a.addDefault()
        meet(a, b)
        assertEquals(listOf(0, 0), listOf(a, b).map { it.practices().size })
        // c adds its own while it is not connected yet.
        c.addDefault()
        assertEquals(1, c.practices().size)
        c.graph.syncTables.forget()
        meet(a, b, c)
        assertEquals(listOf(0, 0, 0), listOf(a, b, c).map { it.practices().size })
    }

    @Test
    fun `the default practice deleted before the devices are connected stays away`() = pair { phone, pc ->
        for (device in listOf(phone, pc)) device.addDefault()
        phone.graph.repository.delete(phone.practices().single().id)
        for (device in listOf(phone, pc)) device.graph.syncTables.forget()
        meet(phone, pc)
        assertEquals(listOf(0, 0), listOf(phone, pc).map { it.practices().size })
    }

    @Test
    fun `the default practice in use is not lost to a deletion from before`() = pair { phone, pc ->
        for (device in listOf(phone, pc)) device.addDefault()
        phone.graph.repository.delete(phone.practices().single().id)
        pc.pass()
        pc.graph.entryWriter.addExtra(pc.practices().single().id, TODAY, minutes = null)
        for (device in listOf(phone, pc)) device.graph.syncTables.forget()
        meet(phone, pc)
        for (device in listOf(phone, pc)) {
            assertEquals(1, device.app.entries(device.practices().single().id).size)
        }
        assertEquals(phone.dump(), pc.dump())
    }
}
