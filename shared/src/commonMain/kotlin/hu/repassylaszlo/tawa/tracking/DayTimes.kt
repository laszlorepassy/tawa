package hu.repassylaszlo.tawa.tracking

import hu.repassylaszlo.tawa.core.data.AppDatabase
import hu.repassylaszlo.tawa.core.data.dao.EntryDao
import hu.repassylaszlo.tawa.core.data.dao.addMalas
import hu.repassylaszlo.tawa.core.data.dao.isMalaDay
import hu.repassylaszlo.tawa.core.data.entity.EntryEntity
import hu.repassylaszlo.tawa.core.data.inTransaction
import hu.repassylaszlo.tawa.domain.model.EntryStatus
import hu.repassylaszlo.tawa.domain.model.Practice
import hu.repassylaszlo.tawa.domain.model.PracticeType
import javax.inject.Inject
import kotlinx.datetime.LocalDate

/** Corrects what was done on a day: how many times, what was forgotten, and what was not so. */
class DayTimes @Inject constructor(
    private val database: AppDatabase,
    private val entryDao: EntryDao,
    private val entryWriter: EntryWriter,
    private val log: MalaLog,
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

    /** Adds the [amount] of a practice to what the day has: minutes of one sitting, malas or times. */
    suspend fun add(practice: Practice, date: LocalDate, amount: Int, note: String) = log.noting(practice.id, date) {
        val slotId = when (practice.practiceType) {
            PracticeType.TIMED -> entryWriter.addExtra(practice.id, date, minutes = amount)
            PracticeType.UNTIMED -> List(amount) { entryWriter.addExtra(practice.id, date) }.lastOrNull()
            PracticeType.COUNT -> {
                entryDao.addMalas(practice.id, date, amount)
                entryDao.findByPracticeAndDate(practice.id, "$date").find { it.isMalaDay }?.slotId
            }
        }
        val text = note.trim()
        if (slotId != null && text.isNotEmpty()) {
            // The malas of a day are one entry, which may have a note already.
            val known = entryDao.findByPracticeAndDate(practice.id, "$date").find { it.slotId == slotId }?.note
            entryDao.setNote(practice.id, "$date", slotId, listOfNotNull(known, text).joinToString("\n"))
        }
    }

    suspend fun delete(practiceId: Long, date: LocalDate, slotIds: List<Long>) = log.noting(practiceId, date) {
        slotIds.forEach { entryDao.deleteByPracticeDateSlot(practiceId, "$date", it) }
    }
}
