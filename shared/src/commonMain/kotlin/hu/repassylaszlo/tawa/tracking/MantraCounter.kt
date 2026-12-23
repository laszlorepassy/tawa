package hu.repassylaszlo.tawa.tracking

import hu.repassylaszlo.tawa.core.data.AppDatabase
import hu.repassylaszlo.tawa.core.data.dao.EntryDao
import hu.repassylaszlo.tawa.core.data.dao.MantraDao
import hu.repassylaszlo.tawa.core.data.dao.addMalas
import hu.repassylaszlo.tawa.core.data.dao.isMalaDay
import hu.repassylaszlo.tawa.core.data.dao.setMalasOfDay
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
    private val entryDao: EntryDao,
) {
    /** The mantra that fills a mala records it for [date]. */
    suspend fun count(practiceId: Long, date: LocalDate) = database.inTransaction {
        val counted = (mantraDao.findLoose(practiceId) ?: return@inTransaction) + 1
        mantraDao.setLoose(practiceId, counted % MANTRAS_PER_MALA)
        if (counted == MANTRAS_PER_MALA) entryDao.addMalas(practiceId, date, 1)
    }

    /** Takes one mantra back, from the malas of [date] said without a reminder when none is loose. */
    suspend fun stepBack(practiceId: Long, date: LocalDate) = database.inTransaction {
        val loose = mantraDao.findLoose(practiceId) ?: return@inTransaction
        if (loose > 0) {
            mantraDao.setLoose(practiceId, loose - 1)
            return@inTransaction
        }
        if (entryDao.findByPracticeAndDate(practiceId, date.toString()).none { it.isMalaDay }) return@inTransaction
        entryDao.addMalas(practiceId, date, -1)
        mantraDao.setLoose(practiceId, MANTRAS_PER_MALA - 1)
    }

    /** Adds [malas] to those of [date], or takes them away if negative. */
    suspend fun add(practiceId: Long, date: LocalDate, malas: Int) =
        database.inTransaction { entryDao.addMalas(practiceId, date, malas) }

    /** Makes the malas of [date] [total]. */
    suspend fun setDay(practiceId: Long, date: LocalDate, total: Int) =
        database.inTransaction { entryDao.setMalasOfDay(practiceId, date, total) }

    /** Lists the mantras in the order of [practiceIds]. */
    suspend fun reorder(practiceIds: List<Long>) = database.inTransaction {
        practiceIds.forEachIndexed { place, practiceId -> mantraDao.setOrder(practiceId, place) }
    }
}
