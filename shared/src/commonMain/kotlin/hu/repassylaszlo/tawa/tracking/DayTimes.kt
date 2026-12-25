package hu.repassylaszlo.tawa.tracking

import hu.repassylaszlo.tawa.core.data.AppDatabase
import hu.repassylaszlo.tawa.core.data.dao.EntryDao
import hu.repassylaszlo.tawa.core.data.entity.EntryEntity
import hu.repassylaszlo.tawa.core.data.inTransaction
import hu.repassylaszlo.tawa.domain.model.EntryStatus
import java.time.LocalDate
import javax.inject.Inject

/** Corrects how many times a practice was done on a day. */
class DayTimes @Inject constructor(
    private val database: AppDatabase,
    private val entryDao: EntryDao,
    private val entryWriter: EntryWriter,
) {
    /**
     * More [times] have no reminder time. Of fewer, those without a note go first, the last recorded before the others;
     * a note goes only with the last of them.
     */
    suspend fun set(practiceId: Long, date: LocalDate, times: Int) = database.inTransaction {
        val done = entryDao.findByPracticeAndDate(practiceId, "$date")
            .filter { it.status == EntryStatus.COMPLETED.name }
        repeat(times - done.size) { entryWriter.addExtra(practiceId, date) }
        val gone = done.sortedWith(compareBy<EntryEntity> { it.note != null }.thenByDescending { it.id })
            .take((done.size - times).coerceAtLeast(0))
        gone.forEach { entryDao.deleteByPracticeDateSlot(practiceId, "$date", it.slotId) }
        val notes = gone.mapNotNull { it.note }
        val heir = (done - gone.toSet()).lastOrNull()
        if (heir != null && notes.isNotEmpty()) {
            val all = (listOfNotNull(heir.note) + notes).joinToString("\n")
            entryDao.setNote(practiceId, "$date", heir.slotId, all)
        }
    }
}
