package hu.repassylaszlo.tawa.tracking

import hu.repassylaszlo.tawa.core.data.dao.EntryDao
import hu.repassylaszlo.tawa.core.data.dao.MantraDao
import hu.repassylaszlo.tawa.core.data.dao.addMalas
import hu.repassylaszlo.tawa.core.data.dao.isMalaDay
import hu.repassylaszlo.tawa.core.data.dao.setMalasOfDay
import javax.inject.Inject
import kotlinx.datetime.LocalDate

/**
 * Counts mantras one by one. The recorded unit stays the mala, so goals, statistics and exports know whole malas
 * only; the mantras below a full one wait in `PracticeEntity.looseMantras`.
 */
class MantraCounter @Inject constructor(
    private val mantraDao: MantraDao,
    private val entryDao: EntryDao,
    private val log: MalaLog,
) {
    /** The mantra that fills a mala records it for [date]. */
    suspend fun count(practiceId: Long, date: LocalDate) = log.noting(practiceId, date) {
        val counted = (mantraDao.findLoose(practiceId) ?: return@noting) + 1
        mantraDao.setLoose(practiceId, counted % MANTRAS_PER_MALA)
        if (counted == MANTRAS_PER_MALA) entryDao.addMalas(practiceId, date, 1)
    }

    /** Takes one mantra back, from the malas of [date] said without a reminder when none is loose. */
    suspend fun stepBack(practiceId: Long, date: LocalDate) = log.noting(practiceId, date) {
        val loose = mantraDao.findLoose(practiceId) ?: return@noting
        if (loose > 0) {
            mantraDao.setLoose(practiceId, loose - 1)
            return@noting
        }
        if (entryDao.findByPracticeAndDate(practiceId, date.toString()).none { it.isMalaDay }) return@noting
        entryDao.addMalas(practiceId, date, -1)
        mantraDao.setLoose(practiceId, MANTRAS_PER_MALA - 1)
    }

    /** Adds [malas] to those of [date], or takes them away if negative. */
    suspend fun add(practiceId: Long, date: LocalDate, malas: Int) =
        log.noting(practiceId, date) { entryDao.addMalas(practiceId, date, malas) }

    /** Makes the malas of [date] [total]. */
    suspend fun setDay(practiceId: Long, date: LocalDate, total: Int) =
        log.noting(practiceId, date) { entryDao.setMalasOfDay(practiceId, date, total) }
}
