package hu.repassylaszlo.tawa.core.data.dao

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Update
import hu.repassylaszlo.tawa.core.data.entity.EntryEntity
import hu.repassylaszlo.tawa.core.data.entity.NO_SLOT
import hu.repassylaszlo.tawa.core.data.entity.OccurrenceState
import hu.repassylaszlo.tawa.core.data.entity.PracticeEntity
import hu.repassylaszlo.tawa.core.data.entity.ReminderOccurrenceEntity
import hu.repassylaszlo.tawa.core.data.entity.ReminderSlotEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PracticeDao {
    @Insert
    suspend fun insert(practice: PracticeEntity): Long

    @Update
    suspend fun update(practice: PracticeEntity)

    @Query("SELECT * FROM practices WHERE id = :id")
    suspend fun findById(id: Long): PracticeEntity?

    @Query("SELECT * FROM practices ORDER BY id")
    fun observeAll(): Flow<List<PracticeEntity>>

    /** One reading of every practice, for work that runs once instead of observing. */
    @Query("SELECT * FROM practices")
    suspend fun findAllSnapshot(): List<PracticeEntity>

    @Query("UPDATE practices SET timerMinutes = :minutes WHERE id = :id")
    suspend fun setTimerMinutes(id: Long, minutes: Int)

    @Query("DELETE FROM practices WHERE id = :id")
    suspend fun deleteById(id: Long)

    /** Deletes every practice and, by `ON DELETE CASCADE`, their reminder times, entries and occurrences. */
    @Query("DELETE FROM practices")
    suspend fun deleteAll()
}

@Dao
interface ReminderSlotDao {
    @Insert
    suspend fun insert(slot: ReminderSlotEntity): Long

    @Update
    suspend fun update(slot: ReminderSlotEntity)

    @Query("SELECT * FROM reminder_slots WHERE practiceId = :practiceId")
    suspend fun findByPracticeId(practiceId: Long): List<ReminderSlotEntity>

    /** The practice list's subtitle names each practice's reminder time (or count). */
    @Query("SELECT * FROM reminder_slots")
    fun observeAll(): Flow<List<ReminderSlotEntity>>

    @Query("DELETE FROM reminder_slots WHERE id = :id")
    suspend fun deleteById(id: Long)
}

/** [upsert] replaces the row that has the same `UNIQUE(practiceId, date, slotId)`, so answering again is safe. */
@Suppress("TooManyFunctions")
@Dao
interface EntryDao {
    @Insert
    suspend fun insert(entry: EntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: EntryEntity): Long

    @Query("SELECT * FROM entries WHERE practiceId = :practiceId AND date = :date")
    suspend fun findByPracticeAndDate(practiceId: Long, date: String): List<EntryEntity>

    @Query("SELECT * FROM entries WHERE practiceId = :practiceId")
    suspend fun findByPracticeId(practiceId: Long): List<EntryEntity>

    /** ISO dates sort in the order of the days, so `BETWEEN` works on them. */
    @Query("SELECT * FROM entries WHERE practiceId = :practiceId AND date BETWEEN :from AND :to")
    suspend fun findByPracticeIdBetweenDates(practiceId: Long, from: String, to: String): List<EntryEntity>

    /**
     * The length of the sitting behind a "Yes" that was recorded when the sitting began. An answer changed
     * since then has none.
     */
    @Query(
        "UPDATE entries SET minutes = :minutes WHERE practiceId = :practiceId AND date = :date AND slotId = :slotId " +
            "AND status = 'COMPLETED'",
    )
    suspend fun setMinutes(practiceId: Long, date: String, slotId: Long, minutes: Int)

    /** The length of a sitting as the owner gives it afterwards, of one stopped early too. */
    @Query(
        "UPDATE entries SET minutes = :minutes WHERE practiceId = :practiceId AND date = :date AND slotId = :slotId " +
            "AND (status = 'COMPLETED' OR (status = 'SKIPPED' AND slotId < 0))",
    )
    suspend fun correctMinutes(practiceId: Long, date: String, slotId: Long, minutes: Int)

    @Query("UPDATE entries SET note = :note WHERE practiceId = :practiceId AND date = :date AND slotId = :slotId")
    suspend fun setNote(practiceId: Long, date: String, slotId: Long, note: String?)

    /** The Today screen's entry source: every practice's rows for one date. */
    @Query("SELECT * FROM entries WHERE date = :date")
    fun observeByDate(date: String): Flow<List<EntryEntity>>

    /** Every practice's rows of some days, for the weekly goals. */
    @Query("SELECT * FROM entries WHERE date BETWEEN :from AND :to")
    fun observeBetweenDates(from: String, to: String): Flow<List<EntryEntity>>

    @Query("SELECT * FROM entries WHERE practiceId = :practiceId AND slotId = :slotId")
    suspend fun findBySlot(practiceId: Long, slotId: Long): List<EntryEntity>

    @Query("SELECT minuteOfDay FROM reminder_slots WHERE id = :slotId")
    suspend fun findSlotTime(slotId: Long): Int?

    @Query("DELETE FROM entries WHERE practiceId = :practiceId AND slotId = :slotId")
    suspend fun deleteBySlot(practiceId: Long, slotId: Long)

    @Query("DELETE FROM entries WHERE practiceId = :practiceId AND date = :date AND slotId = :slotId")
    suspend fun deleteByPracticeDateSlot(practiceId: Long, date: String, slotId: Long)

    /** The last day anything was done: a sitting, one stopped early without a reminder too, or malas. */
    @Query("SELECT MAX(date) FROM entries WHERE status = 'COMPLETED' OR slotId < 0")
    suspend fun findLastDoneDate(): String?

    /** How many entries each practice has, for the delete dialog. A practice without any is absent. */
    @Query("SELECT practiceId, COUNT(*) AS count FROM entries GROUP BY practiceId")
    fun observeCountsByPractice(): Flow<List<PracticeEntryCount>>
}

data class PracticeEntryCount(val practiceId: Long, val count: Int)

private const val CLOSED_STATES =
    "('${OccurrenceState.RESOLVED}', '${OccurrenceState.ABANDONED}', '${OccurrenceState.SUPPRESSED}')"

/** `id` is also the notification id, the `PendingIntent` request code and the suffix of the unique work name. */
@Dao
interface ReminderOccurrenceDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(occurrence: ReminderOccurrenceEntity): Long

    @Query("SELECT * FROM reminder_occurrences WHERE id = :id")
    suspend fun findById(id: Long): ReminderOccurrenceEntity?

    @Query(
        "SELECT * FROM reminder_occurrences " +
            "WHERE practiceId = :practiceId AND slotId = :slotId AND scheduledDate = :scheduledDate",
    )
    suspend fun findByPracticeSlotDate(practiceId: Long, slotId: Long, scheduledDate: String): ReminderOccurrenceEntity?

    @Query("SELECT * FROM reminder_occurrences WHERE practiceId = :practiceId")
    suspend fun findByPracticeId(practiceId: Long): List<ReminderOccurrenceEntity>

    /** Those not in a final state. */
    @Query(
        "SELECT * FROM reminder_occurrences " +
            "WHERE state NOT IN $CLOSED_STATES",
    )
    suspend fun findUnresolved(): List<ReminderOccurrenceEntity>

    /** [findUnresolved] for the Today screen. */
    @Query(
        "SELECT * FROM reminder_occurrences " +
            "WHERE state NOT IN $CLOSED_STATES",
    )
    fun observeUnresolved(): Flow<List<ReminderOccurrenceEntity>>

    /** Whether `AlarmScheduler.schedule` could arm the alarm exactly. */
    @Query("UPDATE reminder_occurrences SET exact = :exact WHERE id = :id")
    suspend fun updateExact(id: Long, exact: Boolean)

    @Query("DELETE FROM reminder_occurrences WHERE id = :id")
    suspend fun deleteById(id: Long)

    /** Closed occurrences of days before [date]; nothing reads them any more. */
    @Query(
        "DELETE FROM reminder_occurrences WHERE scheduledDate < :date " +
            "AND state IN $CLOSED_STATES",
    )
    suspend fun deleteClosedBefore(date: String)

    @Query("DELETE FROM reminder_occurrences WHERE practiceId = :practiceId")
    suspend fun deleteByPracticeId(practiceId: Long)
}

/** The slot id of the day's next entry without a reminder time: negative, so it can never be a real slot's. */
suspend fun EntryDao.nextExtraSlotId(practiceId: Long, date: String): Long =
    minOf(findByPracticeAndDate(practiceId, date).minOfOrNull { it.slotId } ?: NO_SLOT, NO_SLOT) - 1
