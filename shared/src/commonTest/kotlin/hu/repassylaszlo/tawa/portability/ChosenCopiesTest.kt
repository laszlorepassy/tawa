package hu.repassylaszlo.tawa.portability

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChosenCopiesTest {
    @Test
    fun onlyTheAppsOwnNameIsAChosenCopy() {
        assertTrue(isChosenCopy("tawa-before-import-20261223-184500.json"))
        // The weekly backups in the same folder are named as the exports are: never a copy.
        assertFalse(isChosenCopy("tawa-backup-20261223-184500.json"))
        assertFalse(isChosenCopy("tawa-before-import-20261223-184500.json.bak"))
        assertFalse(isChosenCopy("old-tawa-before-import-20261223-184500.json"))
        assertFalse(isChosenCopy("tawa-before-import-20261301-184500.json"))
        assertFalse(isChosenCopy("notes.txt"))
        assertFalse(isChosenCopy(""))
    }

    @Test
    fun theCopyNameFollowsTheBackupName() {
        assertEquals(
            "tawa-before-import-20261223-184500.json",
            chosenCopyName("tawa-backup-20261223-184500.json"),
        )
        val savedAt = chosenCopyTime("tawa-before-import-20261223-184500.json")
        assertEquals(18, savedAt?.hour)
        assertEquals(45, savedAt?.minute)
        assertEquals(23, savedAt?.day)
        assertNull(chosenCopyTime("tawa-backup-20261223-184500.json"))
    }

    @Test
    fun onlyTheOldestCopiesPastTheNewestTenAreRemoved() {
        val copies = (1..12).map { "tawa-before-import-202612${it.toString().padStart(2, '0')}-120000.json" }
        val weekly = listOf("tawa-backup-20261201-120000.json", "tawa-backup-20261202-120000.json")
        val others = listOf("photo.jpg", "tawa-before-import-notes.json")

        val removed = chosenCopiesToRemove(copies.shuffled() + weekly + others)

        assertEquals(copies.take(2), removed)
    }

    @Test
    fun nothingIsRemovedUpToTenCopies() {
        val copies = (1..10).map { "tawa-before-import-202612${it.toString().padStart(2, '0')}-120000.json" }

        assertEquals(emptyList(), chosenCopiesToRemove(copies + "tawa-backup-20261201-120000.json"))
    }
}
