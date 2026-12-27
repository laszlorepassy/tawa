package hu.repassylaszlo.tawa.core.data.dao

import androidx.room3.Dao
import androidx.room3.Query
import kotlinx.coroutines.flow.Flow

/** A counted practice, as its page shows it. */
data class MalaPractice(
    val id: Long,
    val name: String,
    val colorArgb: Int,
    val malaOffset: Int,
    val looseMantras: Int = 0,
    val mantraGoal: Int? = null,
)

/** Where a practice is in the list. */
data class PracticePlace(val id: Long, val place: Int)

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
            "WHERE archived = 0 AND practiceType = 'COUNT' ORDER BY id",
    )
    fun observePractices(): Flow<List<MalaPractice>>

    @Query(
        "SELECT practiceId, date, SUM(value) AS malas, " +
            "SUM(CASE WHEN slotId < 0 THEN value ELSE 0 END) AS extras FROM entries " +
            "WHERE status = 'COMPLETED' AND value IS NOT NULL GROUP BY practiceId, date",
    )
    fun observeDays(): Flow<List<MalaDay>>

    /** All the malas of a practice, an archived one too. */
    @Query(
        "SELECT malaOffset + (SELECT COALESCE(SUM(value), 0) FROM entries " +
            "WHERE practiceId = :practiceId AND status = 'COMPLETED') FROM practices WHERE id = :practiceId",
    )
    fun observeTotal(practiceId: Long): Flow<Int?>

    @Query("SELECT id, mantraOrder AS place FROM practices WHERE mantraOrder IS NOT NULL")
    fun observePlaces(): Flow<List<PracticePlace>>

    @Query("SELECT looseMantras FROM practices WHERE id = :practiceId")
    suspend fun findLoose(practiceId: Long): Int?

    @Query("UPDATE practices SET looseMantras = :mantras WHERE id = :practiceId")
    suspend fun setLoose(practiceId: Long, mantras: Int)

    @Query("UPDATE practices SET mantraOrder = :place WHERE id = :practiceId")
    suspend fun setOrder(practiceId: Long, place: Int)
}
