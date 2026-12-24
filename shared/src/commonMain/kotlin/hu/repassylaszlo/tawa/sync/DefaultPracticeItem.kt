package hu.repassylaszlo.tawa.sync

import hu.repassylaszlo.tawa.core.data.dao.SyncDao
import hu.repassylaszlo.tawa.core.data.entity.PracticeEntity
import hu.repassylaszlo.tawa.core.data.entity.SyncItemEntity

/**
 * The name of the default practice in the sync. Each device adds that practice by itself, so with a name of their own
 * they would not know that it is the same one: once deleted on one of them, it would come back from another.
 */
private val DEFAULT_PRACTICE = practiceKey("default-practice")

/** Whether there is such a practice here or on a device this one is in sync with, or there was one. */
internal suspend fun SyncDao.knowsDefaultPractice(): Boolean = findDefaultPractice() != null

/** [row] was just added as the default practice. Any change of it on any device is later than this. */
internal suspend fun SyncDao.nameDefaultPractice(row: PracticeEntity) =
    saveItems(listOf(SyncItem(DEFAULT_PRACTICE, at = 0, content = row.toContent()).toEntity(row.id)))

/**
 * Forgets everything the other devices were told, except of the default practice while it is as the app made it, or
 * once it was deleted. One in use is like any other practice then: it can no longer be lost to such a deletion.
 */
internal suspend fun SyncDao.forgetItems() {
    val kept = findDefaultPractice()?.let { stillDefault(it) }
    deleteAllItems()
    kept?.let { saveItems(listOf(it)) }
}

private suspend fun SyncDao.findDefaultPractice(): SyncItemEntity? = findItems().find {
    it.kind == DEFAULT_PRACTICE.kind.name && it.practice == DEFAULT_PRACTICE.practice && it.uid == DEFAULT_PRACTICE.uid
}

private suspend fun SyncDao.stillDefault(item: SyncItemEntity): SyncItemEntity? {
    if (item.aliasOf != null) return null
    val row = findPractices().find { it.id == item.localId }
    return when {
        item.content == null || row == null -> item.copy(content = null, localId = null)
        item.atEpochMs == 0L && item.toItem().content == row.toContent() && !isUsed(row.id) -> item
        else -> null
    }
}

private suspend fun SyncDao.isUsed(practice: Long): Boolean =
    findSlots().any { it.practiceId == practice } || findEntries().any { it.practiceId == practice }
