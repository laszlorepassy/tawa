package hu.repassylaszlo.tawa.core.data.dao

import androidx.room.Dao
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** A counted practice as the Statistics tab lists it. */
data class MalaPractice(val id: Long, val name: String, val colorArgb: Int, val malaOffset: Int)

/** The malas recorded for one practice on one day. */
data class MalaDay(val practiceId: Long, val date: String, val malas: Int)

/**
 * One completed entry, or sitting stopped early ([interrupted]), with what the Statistics tab says of it.
 * [minuteOfDay] is its reminder time, `null` without one; an extra sitting or extra malas have a negative
 * [slotId].
 */
data class DoneEntry(
    val practiceId: Long,
    val name: String,
    val colorArgb: Int,
    val practiceType: String,
    val date: String,
    val slotId: Long,
    val minuteOfDay: Int?,
    val value: Int?,
    val minutes: Int?,
    val interrupted: Boolean = false,
)

/**
 * What was done on each day, mala totals and daily counts. Every completed entry with a count belongs to the
 * practice, whether it answered a reminder or was added on its own (see `EntryWriter.addExtra`).
 */
@Dao
interface StatisticsDao {
    @Query(
        "SELECT id, name, colorArgb, malaOffset FROM practices " +
            "WHERE archived = 0 AND practiceType = 'COUNT' ORDER BY id",
    )
    fun observePractices(): Flow<List<MalaPractice>>

    @Query(
        "SELECT practiceId, date, SUM(value) AS malas FROM entries " +
            "WHERE status = 'COMPLETED' AND value IS NOT NULL GROUP BY practiceId, date",
    )
    fun observeDays(): Flow<List<MalaDay>>

    /** Newest day first, archived practices included; within a day by practice and time, extras last. */
    @Query(
        "SELECT entries.practiceId, practices.name, practices.colorArgb, practices.practiceType, entries.date, " +
            "entries.slotId, COALESCE(entries.minuteOfDay, reminder_slots.minuteOfDay) AS minuteOfDay, " +
            "entries.value, entries.minutes, " +
            "entries.status = 'SKIPPED' AS interrupted FROM entries " +
            "JOIN practices ON practices.id = entries.practiceId " +
            "LEFT JOIN reminder_slots ON reminder_slots.id = entries.slotId " +
            "WHERE entries.status = 'COMPLETED' OR (entries.status = 'SKIPPED' AND entries.slotId < 0) " +
            "ORDER BY entries.date DESC, entries.practiceId, " +
            "COALESCE(entries.minuteOfDay, reminder_slots.minuteOfDay) IS NULL, " +
            "COALESCE(entries.minuteOfDay, reminder_slots.minuteOfDay), entries.id",
    )
    fun observeDone(): Flow<List<DoneEntry>>

    /** Makes the practice's total [total] without touching any recorded day. */
    @Query(
        "UPDATE practices SET malaOffset = :total - (SELECT COALESCE(SUM(value), 0) FROM entries " +
            "WHERE entries.practiceId = practices.id AND status = 'COMPLETED') WHERE id = :practiceId",
    )
    suspend fun setTotal(practiceId: Long, total: Int)
}
