package hu.repassylaszlo.tawa.core.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import hu.repassylaszlo.tawa.core.data.entity.EntryEntity
import hu.repassylaszlo.tawa.core.data.entity.PracticeEntity
import hu.repassylaszlo.tawa.core.data.entity.ReminderOccurrenceEntity
import hu.repassylaszlo.tawa.core.data.entity.ReminderSlotEntity
import hu.repassylaszlo.tawa.core.data.entity.SyncItemEntity

/** The journal of the sync, and the whole tables it is compared with. */
@Dao
interface SyncDao {
    @Query("SELECT * FROM sync_items")
    suspend fun findItems(): List<SyncItemEntity>

    /** What is known of one practice; [practice] is its shared name. */
    @Query("SELECT * FROM sync_items WHERE kind = 'PRACTICE' AND practice = :practice")
    suspend fun findPracticeItem(practice: String): SyncItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveItems(items: List<SyncItemEntity>)

    @Delete
    suspend fun deleteItems(items: List<SyncItemEntity>)

    @Query("DELETE FROM sync_items")
    suspend fun deleteAllItems()

    @Query("SELECT * FROM practices")
    suspend fun findPractices(): List<PracticeEntity>

    @Query("SELECT * FROM reminder_slots")
    suspend fun findSlots(): List<ReminderSlotEntity>

    @Query("SELECT * FROM entries")
    suspend fun findEntries(): List<EntryEntity>

    @Query("SELECT * FROM reminder_occurrences")
    suspend fun findOccurrences(): List<ReminderOccurrenceEntity>
}
