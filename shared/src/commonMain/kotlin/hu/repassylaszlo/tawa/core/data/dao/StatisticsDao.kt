package hu.repassylaszlo.tawa.core.data.dao

import androidx.room3.Dao
import androidx.room3.Query
import kotlinx.coroutines.flow.Flow

/**
 * One completed entry, or sitting stopped early ([interrupted]), with what the Statistics screen says of it.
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
    val note: String? = null,
)

/** What was done on each day. */
@Dao
interface StatisticsDao {
    /** Newest day first, archived practices included; within a day by practice and time, extras last. */
    @Query(
        "SELECT entries.practiceId, practices.name, practices.colorArgb, practices.practiceType, entries.date, " +
            "entries.slotId, COALESCE(entries.minuteOfDay, reminder_slots.minuteOfDay) AS minuteOfDay, " +
            "entries.value, entries.minutes, entries.note, " +
            "entries.status = 'SKIPPED' AS interrupted FROM entries " +
            "JOIN practices ON practices.id = entries.practiceId " +
            "LEFT JOIN reminder_slots ON reminder_slots.id = entries.slotId " +
            "WHERE entries.status = 'COMPLETED' OR (entries.status = 'SKIPPED' AND entries.slotId < 0) " +
            "ORDER BY entries.date DESC, entries.practiceId, " +
            "COALESCE(entries.minuteOfDay, reminder_slots.minuteOfDay) IS NULL, " +
            "COALESCE(entries.minuteOfDay, reminder_slots.minuteOfDay), entries.id",
    )
    fun observeDone(): Flow<List<DoneEntry>>
}
