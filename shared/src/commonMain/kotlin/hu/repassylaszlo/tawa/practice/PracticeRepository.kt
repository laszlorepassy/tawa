package hu.repassylaszlo.tawa.practice

import hu.repassylaszlo.tawa.core.data.AppDatabase
import hu.repassylaszlo.tawa.core.data.Daos
import hu.repassylaszlo.tawa.core.data.dao.addMalas
import hu.repassylaszlo.tawa.core.data.dao.nextExtraSlotId
import hu.repassylaszlo.tawa.core.data.entity.PracticeEntity
import hu.repassylaszlo.tawa.core.data.inTransaction
import hu.repassylaszlo.tawa.core.data.mapper.toDomain
import hu.repassylaszlo.tawa.core.data.mapper.toEntity
import hu.repassylaszlo.tawa.core.time.TimeProvider
import hu.repassylaszlo.tawa.domain.model.EntryStatus
import hu.repassylaszlo.tawa.domain.model.MAX_TIMER_MINUTES
import hu.repassylaszlo.tawa.domain.model.MIN_TIMER_MINUTES
import hu.repassylaszlo.tawa.domain.model.Practice
import hu.repassylaszlo.tawa.domain.model.ReminderSlot
import hu.repassylaszlo.tawa.scheduling.OccurrencePlanner
import hu.repassylaszlo.tawa.scheduling.ReminderAlarms
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import javax.inject.Inject

class PracticeRepository @Inject constructor(
    private val daos: Daos,
    private val database: AppDatabase,
    private val occurrencePlanner: OccurrencePlanner,
    private val timeProvider: TimeProvider,
    private val alarms: ReminderAlarms,
) {
    fun observeAll(): Flow<List<Practice>> = daos.practiceDao.observeAll().map(::toDomainPractices)

    /** Every practice's reminder times by practice id. A practice without any is absent. */
    val reminderSlots: Flow<Map<Long, List<ReminderSlot>>> =
        daos.reminderSlotDao.observeAll().map { slots -> slots.map { it.toDomain() }.groupBy { it.practiceId } }

    suspend fun findById(practiceId: Long): Practice? = daos.practiceDao.findById(practiceId)?.toDomain()

    suspend fun findSlotsFor(practiceId: Long): List<ReminderSlot> =
        daos.reminderSlotDao.findByPracticeId(practiceId).map { it.toDomain() }

    /**
     * The malas from before the app. Fewer than none, which former versions could leave, are shown as none. A property,
     * because of detekt's `TooManyFunctions`.
     */
    val findEarlierMalas: suspend (practiceId: Long) -> Int = { practiceId ->
        (daos.practiceDao.findById(practiceId)?.malaOffset ?: 0).coerceAtLeast(0)
    }

    /** The length of the sittings of a practice, as chosen on its page. A property for the same reason. */
    val setTimerMinutes: suspend (practiceId: Long, minutes: Int) -> Unit = { practiceId, minutes ->
        daos.practiceDao.setTimerMinutes(practiceId, minutes.coerceIn(MIN_TIMER_MINUTES, MAX_TIMER_MINUTES))
    }

    /** The length of a sitting begun at the reminder time [slotId], or at none. */
    suspend fun findSittingMinutes(practiceId: Long, slotId: Long?): Int? =
        daos.reminderSlotDao.findSittingMinutes(practiceId, slotId)

    /** [practice] has the sentinel `id = 0`; returns the real id. */
    suspend fun create(practice: Practice, slots: List<ReminderSlot> = emptyList(), earlierMalas: Int? = null): Long =
        database.inTransaction {
            val id = daos.practiceDao.insert(practice.toEntity().copy(malaOffset = earlierMalas ?: 0))
            syncSlots(id, slots)
            occurrencePlanner.replanAll()
            id
        }

    /** [earlierMalas] is `null` unless it was changed: another device may have changed it since the form was opened. */
    suspend fun update(practice: Practice, slots: List<ReminderSlot> = emptyList(), earlierMalas: Int? = null) {
        database.inTransaction {
            // The editor knows nothing of these: an edit must not unarchive the practice, move its creation
            // date, reset its mala counts unasked, or change its place among the mantras or the length of its sittings.
            val stored = daos.practiceDao.findById(practice.id)
            val edited = practice.toEntity()
            daos.practiceDao.update(
                stored?.let {
                    edited.copy(
                        createdAt = it.createdAt,
                        timerMinutes = it.timerMinutes,
                        malaOffset = earlierMalas ?: it.malaOffset,
                        mantraOrder = it.mantraOrder,
                        looseMantras = it.looseMantras,
                        archived = it.archived,
                        archivedAt = it.archivedAt,
                    )
                } ?: edited,
            )
            syncSlots(practice.id, slots)
            occurrencePlanner.replanAll()
        }
    }

    /** The days spent archived are not filled in afterwards. */
    suspend fun setArchived(practiceId: Long, archived: Boolean) {
        database.inTransaction {
            val existing = requireNotNull(daos.practiceDao.findById(practiceId)) { "Practice $practiceId not found" }
            daos.practiceDao.update(
                existing.copy(
                    archived = archived,
                    archivedAt = if (archived) timeProvider.today().toString() else null,
                ),
            )
            occurrencePlanner.replanAll()
        }
    }

    /**
     * Removes a reminder time. What was done at it stays, as extra sittings or malas of their days with the
     * time they had; only its "No" and "Skip" answers go.
     */
    suspend fun deleteSlot(practiceId: Long, slotId: Long) {
        database.inTransaction {
            val time = daos.entryDao.findSlotTime(slotId)
            daos.entryDao.findBySlot(practiceId, slotId)
                .filter { it.status == EntryStatus.COMPLETED.name }
                .forEach { entry ->
                    val malas = entry.value
                    if (malas != null) {
                        daos.entryDao.addMalas(practiceId, LocalDate.parse(entry.date), malas)
                        return@forEach
                    }
                    val extraId = daos.entryDao.nextExtraSlotId(practiceId, entry.date)
                    daos.entryDao.insert(
                        entry.copy(id = 0, slotId = extraId, minuteOfDay = entry.minuteOfDay ?: time),
                    )
                }
            daos.entryDao.deleteBySlot(practiceId, slotId)
            daos.reminderOccurrenceDao.findByPracticeId(practiceId).filter { it.slotId == slotId }.forEach {
                alarms.cancel(it.id)
                daos.reminderOccurrenceDao.deleteById(it.id)
            }
            daos.reminderSlotDao.deleteById(slotId)
        }
    }

    /**
     * Deletes the practice with its reminder times, entries and occurrences (`ForeignKey.CASCADE`). The alarms have to
     * be listed before that.
     */
    suspend fun delete(practiceId: Long) {
        val armedIds = daos.reminderOccurrenceDao.findByPracticeId(practiceId).map { it.id }
        database.inTransaction { daos.practiceDao.deleteById(practiceId) }
        armedIds.forEach { alarms.cancel(it) }
    }

    private suspend fun syncSlots(practiceId: Long, slots: List<ReminderSlot>) {
        val stored = daos.reminderSlotDao.findByPracticeId(practiceId).associateBy { it.id }
        val keptIds = slots.map { it.id }.toSet()
        (stored.keys - keptIds).forEach { deleteSlot(practiceId, it) }
        // Two reminders may trade times, and no two rows may have the same one even for a moment.
        slots.mapNotNull { slot -> stored[slot.id]?.takeIf { it.minuteOfDay != slot.minuteOfDay } }
            .forEach { daos.reminderSlotDao.update(it.copy(minuteOfDay = -it.id.toInt())) }
        slots.forEach { slot ->
            val entity = slot.copy(practiceId = practiceId).toEntity()
            if (slot.id == 0L) daos.reminderSlotDao.insert(entity) else daos.reminderSlotDao.update(entity)
        }
    }
}

private fun toDomainPractices(entities: List<PracticeEntity>): List<Practice> = entities.map { it.toDomain() }
