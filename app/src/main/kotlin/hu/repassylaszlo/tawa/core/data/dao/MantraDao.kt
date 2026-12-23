package hu.repassylaszlo.tawa.core.data.dao

import androidx.room.Dao
import androidx.room.Query
import hu.repassylaszlo.tawa.core.data.entity.EntryEntity
import kotlinx.coroutines.flow.Flow

/** A counted practice as the Mantras screen lists it. */
data class MalaPractice(
    val id: Long,
    val name: String,
    val colorArgb: Int,
    val malaOffset: Int,
    val looseMantras: Int = 0,
)

/** The malas recorded for one practice on one day; [extras] of its entries answer no reminder. */
data class MalaDay(val practiceId: Long, val date: String, val malas: Int, val extras: Int = 0)

/**
 * Mala totals and daily counts. Every completed entry with a count belongs to the practice, whether it answered a
 * reminder or was added on its own (see `EntryWriter.addExtra`).
 */
@Dao
interface MantraDao {
    @Query(
        "SELECT id, name, colorArgb, malaOffset, looseMantras FROM practices " +
            "WHERE archived = 0 AND practiceType = 'COUNT' ORDER BY mantraOrder IS NULL, mantraOrder, id",
    )
    fun observePractices(): Flow<List<MalaPractice>>

    @Query(
        "SELECT practiceId, date, SUM(value) AS malas, SUM(slotId < 0) AS extras FROM entries " +
            "WHERE status = 'COMPLETED' AND value IS NOT NULL GROUP BY practiceId, date",
    )
    fun observeDays(): Flow<List<MalaDay>>

    /** Makes the practice's total [total] whole malas without touching any recorded day. */
    @Query(
        "UPDATE practices SET looseMantras = 0, malaOffset = :total - (SELECT COALESCE(SUM(value), 0) FROM entries " +
            "WHERE entries.practiceId = practices.id AND status = 'COMPLETED') WHERE id = :practiceId",
    )
    suspend fun setTotal(practiceId: Long, total: Int)

    @Query("SELECT looseMantras FROM practices WHERE id = :practiceId")
    suspend fun findLoose(practiceId: Long): Int?

    @Query("UPDATE practices SET looseMantras = :mantras WHERE id = :practiceId")
    suspend fun setLoose(practiceId: Long, mantras: Int)

    @Query("UPDATE practices SET mantraOrder = :place WHERE id = :practiceId")
    suspend fun setOrder(practiceId: Long, place: Int)

    /** The malas added last on [date] without a reminder: each extra entry has a lower slot id than the one before. */
    @Query(
        "SELECT * FROM entries WHERE practiceId = :practiceId AND date = :date AND slotId < 0 " +
            "AND status = 'COMPLETED' AND value IS NOT NULL ORDER BY slotId LIMIT 1",
    )
    suspend fun findLastExtra(practiceId: Long, date: String): EntryEntity?
}
