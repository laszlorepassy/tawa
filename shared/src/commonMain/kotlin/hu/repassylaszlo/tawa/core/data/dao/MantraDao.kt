package hu.repassylaszlo.tawa.core.data.dao

import androidx.room.Dao
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** A counted practice as the Mantras screen lists it. */
data class MalaPractice(
    val id: Long,
    val name: String,
    val colorArgb: Int,
    val malaOffset: Int,
    val looseMantras: Int = 0,
    val mantraGoal: Int? = null,
)

/** The malas recorded for one practice on one day; [extras] of them answer no reminder. */
data class MalaDay(val practiceId: Long, val date: String, val malas: Int, val extras: Int = 0)

/**
 * Mala totals and daily counts. Every completed entry with a count belongs to the practice, whether it answered a
 * reminder or was added on its own (see `addMalas`).
 */
@Dao
interface MantraDao {
    @Query(
        "SELECT id, name, colorArgb, malaOffset, looseMantras, mantraGoal FROM practices " +
            "WHERE archived = 0 AND practiceType = 'COUNT' ORDER BY mantraOrder IS NULL, mantraOrder, id",
    )
    fun observePractices(): Flow<List<MalaPractice>>

    @Query(
        "SELECT practiceId, date, SUM(value) AS malas, " +
            "SUM(CASE WHEN slotId < 0 THEN value ELSE 0 END) AS extras FROM entries " +
            "WHERE status = 'COMPLETED' AND value IS NOT NULL GROUP BY practiceId, date",
    )
    fun observeDays(): Flow<List<MalaDay>>

    @Query("SELECT looseMantras FROM practices WHERE id = :practiceId")
    suspend fun findLoose(practiceId: Long): Int?

    @Query("UPDATE practices SET looseMantras = :mantras WHERE id = :practiceId")
    suspend fun setLoose(practiceId: Long, mantras: Int)

    @Query("UPDATE practices SET mantraOrder = :place WHERE id = :practiceId")
    suspend fun setOrder(practiceId: Long, place: Int)
}
