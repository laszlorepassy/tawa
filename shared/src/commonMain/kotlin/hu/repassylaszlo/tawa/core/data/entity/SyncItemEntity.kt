package hu.repassylaszlo.tawa.core.data.entity

import androidx.room3.Entity

/**
 * What the other devices were told of one practice, reminder time, entry or mala count, under a name all of them use.
 * It stays when the thing itself is deleted: without [content] it says that it is gone, or with [aliasOf] that
 * it became one with another.
 */
@Entity(tableName = "sync_items", primaryKeys = ["kind", "practice", "uid"])
data class SyncItemEntity(
    val kind: String,
    /** The shared name of the practice this is, or belongs to. */
    val practice: String,
    val uid: String,
    /** When it last changed. */
    val atEpochMs: Long,
    /** JSON of `SyncContent`. */
    val content: String?,
    val aliasOf: String?,
    /** The row here: the id of a practice or a reminder time, the slot id of an extra entry. */
    val localId: Long?,
)
