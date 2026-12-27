package hu.repassylaszlo.tawa.portability

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A folder of the app's own copies with room for [capacity] characters, as a browser's local storage has. */
private class RoomFolder(private val capacity: Int) : OwnBackupFolder {
    val files = mutableMapOf<String, String>()

    override fun names(): List<String> = files.keys.sorted()

    override fun read(name: String): String? = files[name]

    override suspend fun write(name: String, text: String): String? {
        val others = files.filterKeys { it != name }.values.sumOf { it.length }
        if (others + text.length > capacity) return null
        files[name] = text
        return name
    }

    override suspend fun delete(id: String) {
        files.remove(id)
    }
}

private class RoomPlaces(override val own: RoomFolder) : BackupPlaces {
    override fun open(address: String): BackupFolder = error("Not used here")

    override suspend fun nameOf(address: String): String = error("Not used here")

    override suspend fun keep(address: String) = error("Not used here")

    override suspend fun forget(address: String) = error("Not used here")
}

private fun copyName(day: Int) = "tawa-backup-202612${day.toString().padStart(2, '0')}-120000.json"

class SafetyCopiesTest {
    @Test
    fun theOldestCopiesOutsideTheNewestThreeAreRemovedAfterAWrite() = runTest {
        val folder = RoomFolder(capacity = Int.MAX_VALUE)
        val copies = SafetyCopies(RoomPlaces(folder))

        (1..5).forEach { assertTrue(copies.keep(copyName(it), "data $it")) }

        assertEquals(listOf(copyName(3), copyName(4), copyName(5)), folder.names())
    }

    @Test
    fun aFullBrowserMakesRoomForTheNewCopyAndDoesNotStayFull() = runTest {
        // Three copies of ten characters fill the room exactly.
        val folder = RoomFolder(capacity = 30)
        val copies = SafetyCopies(RoomPlaces(folder))
        (1..3).forEach { assertTrue(copies.keep(copyName(it), "0123456789")) }

        // Every later import used to fail here, as the old copies were never deleted.
        assertTrue(copies.keep(copyName(4), "abcdefghij"))
        assertTrue(copies.keep(copyName(5), "klmnopqrst"))

        assertEquals(listOf(copyName(3), copyName(4), copyName(5)), folder.names())
    }

    @Test
    fun theNewestCopyIsKeptWhenTheNewOneDoesNotFitAtAll() = runTest {
        val folder = RoomFolder(capacity = 30)
        val copies = SafetyCopies(RoomPlaces(folder))
        (1..3).forEach { assertTrue(copies.keep(copyName(it), "0123456789")) }

        // Even alone, the newest copy and this one would be larger than the room.
        assertFalse(copies.keep(copyName(4), "x".repeat(25)))

        assertEquals(mapOf(copyName(3) to "0123456789"), folder.files)
    }

    @Test
    fun onlyTheCopiesOlderThanTheNewestAreRemovedForRoom() {
        assertEquals(listOf("a", "b"), ownCopiesToRemoveForRoom(listOf("c", "a", "b")))
        assertEquals(emptyList(), ownCopiesToRemoveForRoom(listOf("a")))
        assertEquals(emptyList(), ownCopiesToRemoveForRoom(emptyList()))
    }

    @Test
    fun theRoutineRemovalKeepsTheNewestThree() {
        assertEquals(listOf("a"), ownCopiesToRemove(listOf("d", "a", "c", "b")))
        assertEquals(emptyList(), ownCopiesToRemove(listOf("a", "b", "c")))
    }
}
