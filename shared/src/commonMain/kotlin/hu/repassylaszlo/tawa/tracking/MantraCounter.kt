package hu.repassylaszlo.tawa.tracking

import hu.repassylaszlo.tawa.core.data.AppDatabase
import hu.repassylaszlo.tawa.core.data.dao.MantraDao
import hu.repassylaszlo.tawa.core.data.inTransaction
import java.time.LocalDate
import javax.inject.Inject

/**
 * Counts mantras one by one. The recorded unit stays the mala, so goals, statistics and exports know whole malas
 * only; the mantras below a full one wait in `PracticeEntity.looseMantras`.
 */
class MantraCounter @Inject constructor(
    private val database: AppDatabase,
    private val mantraDao: MantraDao,
    private val entryWriter: EntryWriter,
) {
    /** The mantra that fills a mala records it for [date]. */
    suspend fun count(practiceId: Long, date: LocalDate) = database.inTransaction {
        val counted = (mantraDao.findLoose(practiceId) ?: return@inTransaction) + 1
        mantraDao.setLoose(practiceId, counted % MANTRAS_PER_MALA)
        if (counted == MANTRAS_PER_MALA) entryWriter.addExtra(practiceId, date, value = 1)
    }

    /** Takes one mantra back, from the malas added last on [date] when none is loose. */
    suspend fun stepBack(practiceId: Long, date: LocalDate) = database.inTransaction {
        val loose = mantraDao.findLoose(practiceId) ?: return@inTransaction
        if (loose > 0) {
            mantraDao.setLoose(practiceId, loose - 1)
            return@inTransaction
        }
        val malas = takeBackLast(practiceId, date) ?: return@inTransaction
        if (malas > 1) entryWriter.addExtra(practiceId, date, value = malas - 1)
        mantraDao.setLoose(practiceId, MANTRAS_PER_MALA - 1)
    }

    /** Deletes what was added last on [date] without a reminder, and returns its malas. */
    suspend fun takeBackLast(practiceId: Long, date: LocalDate): Int? {
        val last = mantraDao.findLastExtra(practiceId, date.toString()) ?: return null
        entryWriter.clearAnswer(practiceId, date, last.slotId)
        return last.value
    }

    /** Lists the mantras in the order of [practiceIds]. */
    suspend fun reorder(practiceIds: List<Long>) = database.inTransaction {
        practiceIds.forEachIndexed { place, practiceId -> mantraDao.setOrder(practiceId, place) }
    }
}
