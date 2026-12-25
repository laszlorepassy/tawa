package hu.repassylaszlo.tawa.sync

import hu.repassylaszlo.tawa.core.data.dao.SyncDao
import hu.repassylaszlo.tawa.core.data.entity.PracticeEntity
import hu.repassylaszlo.tawa.core.data.entity.SyncItemEntity

/**
 * The names of the practice of the open sittings in the sync, one after the other: each device makes it by itself, and
 * a shared name tells that it is the same one. A deleted one stays deleted everywhere, so the next has another name.
 */
private val NAMES = generateSequence(1) { it + 1 }.map { if (it == 1) "open-practice" else "open-practice-$it" }

/** The row of the practice of the open sittings here, whichever device made it; `null` if none is left. */
internal suspend fun SyncDao.findOpenPracticeRow(): Long? {
    for (name in NAMES) {
        val item = findPracticeItem(name) ?: return null
        val row = followed(item).localId
        if (row != null && findPractices().any { it.id == row }) return row
    }
    return null
}

/** [row] was just added as the practice of the open sittings. Any change of it on any device is later than this. */
internal suspend fun SyncDao.nameOpenPractice(row: PracticeEntity) {
    val name = NAMES.first { findPracticeItem(it) == null }
    saveItems(listOf(SyncItem(practiceKey(name), at = 0, content = row.toContent()).toEntity(row.id)))
}

private suspend fun SyncDao.followed(item: SyncItemEntity): SyncItemEntity {
    var last = item
    val seen = mutableSetOf(item.practice)
    while (true) {
        val next = last.aliasOf?.takeIf(seen::add)?.let { findPracticeItem(it) } ?: return last
        last = next
    }
}
