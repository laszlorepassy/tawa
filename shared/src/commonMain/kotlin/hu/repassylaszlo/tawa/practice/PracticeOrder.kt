package hu.repassylaszlo.tawa.practice

import hu.repassylaszlo.tawa.core.data.AppDatabase
import hu.repassylaszlo.tawa.core.data.dao.MantraDao
import hu.repassylaszlo.tawa.core.data.inTransaction
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** The order of the practices as their owner arranged them. It is stored where that of the mantras used to be. */
class PracticeOrder @Inject constructor(
    private val database: AppDatabase,
    private val mantraDao: MantraDao,
) {
    /** By the id of the practice; one that was never arranged is not in it. */
    val places: Flow<Map<Long, Int>> = mantraDao.observePlaces()
        .map { places -> places.associate { it.id to it.place } }

    /** Lists the practices in the order of [practiceIds]. */
    suspend fun arrange(practiceIds: List<Long>) = database.inTransaction {
        practiceIds.forEachIndexed { place, practiceId -> mantraDao.setOrder(practiceId, place) }
    }
}
