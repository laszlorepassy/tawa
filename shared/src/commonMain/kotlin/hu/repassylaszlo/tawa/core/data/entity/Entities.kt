package hu.repassylaszlo.tawa.core.data.entity

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey
import hu.repassylaszlo.tawa.domain.model.DEFAULT_TIMER_MINUTES
import hu.repassylaszlo.tawa.domain.model.MIN_DAILY_GOAL
import hu.repassylaszlo.tawa.domain.model.PracticeType

@Entity(tableName = "practices")
data class PracticeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val colorArgb: Int,
    val notes: String?,
    val archived: Boolean = false,
    val archivedAt: String?,
    val createdAt: String,
    /** Meditation countdown length. */
    val timerMinutes: Int = DEFAULT_TIMER_MINUTES,
    /** [PracticeType] by name. */
    val practiceType: String = PracticeType.TIMED.name,
    val dailyGoal: Int = MIN_DAILY_GOAL,
    /**
     * Malas said outside the app's own entries: the total is this plus every recorded mala. Setting the total
     * only moves this number, so no day's count changes; it is negative when the total was set below what is
     * recorded.
     */
    val malaOffset: Int = 0,
    /** The place on the Mantras screen; `null`, at the end, until the owner changes the order. */
    val mantraOrder: Int? = null,
    /** Mantras counted one by one towards the next mala. A full mala becomes an entry of its day. */
    @ColumnInfo(defaultValue = "0") val looseMantras: Int = 0,
    /** The mantras to be said in all; `null` without such a goal. */
    val mantraGoal: Int? = null,
    /** See `Practice.weeklyGoal`. */
    val weeklyGoal: Int? = null,
)

@Entity(
    tableName = "reminder_slots",
    foreignKeys = [
        ForeignKey(
            entity = PracticeEntity::class,
            parentColumns = ["id"],
            childColumns = ["practiceId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["practiceId", "minuteOfDay"], unique = true)],
)
data class ReminderSlotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val practiceId: Long,
    val minuteOfDay: Int,
    val enabled: Boolean = true,
    /** Not used any more: earlier versions gave a reminder time a length of its own. */
    val timerMinutes: Int? = null,
)

/**
 * `slotId` of an entry, or of an occurrence, that belongs to no reminder time. Room's ids start from 1, so it is never
 * a real one.
 */
const val NO_SLOT = 0L

@Entity(
    tableName = "entries",
    foreignKeys = [
        ForeignKey(
            entity = PracticeEntity::class,
            parentColumns = ["id"],
            childColumns = ["practiceId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["practiceId", "date", "slotId"], unique = true),
        Index(value = ["practiceId", "date"], name = "idx_entries_practice_date"),
    ],
)
data class EntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val practiceId: Long,
    val date: String,
    val slotId: Long = NO_SLOT,
    val status: String,
    val value: Int?,
    /** When it was answered; for malas only the day, see `malaTime`. */
    val answeredAt: String,
    val source: String,
    /**
     * The length of the countdown that was sat through; `null` when it is not known, as after a "Yes" without
     * the timer.
     */
    val minutes: Int? = null,
    /** The reminder time as it was when answered, so a later change of the time leaves past days alone. */
    val minuteOfDay: Int? = null,
    /** What the user wrote about the sitting. */
    val note: String? = null,
)

@Entity(
    tableName = "reminder_occurrences",
    foreignKeys = [
        ForeignKey(
            entity = PracticeEntity::class,
            parentColumns = ["id"],
            childColumns = ["practiceId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["practiceId", "slotId", "scheduledDate"], unique = true),
        Index(value = ["state"], name = "idx_occ_state"),
        Index(value = ["resolveDeadlineMs"], name = "idx_occ_deadline"),
    ],
)
data class ReminderOccurrenceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val practiceId: Long,
    val slotId: Long = NO_SLOT,
    val scheduledDate: String,
    val scheduledAtEpochMs: Long,
    /** One of [OccurrenceState]. */
    val state: String,
    val exact: Boolean = true,
    val notifiedAtEpochMs: Long? = null,
    val resolveDeadlineMs: Long,
)

/** The values of [ReminderOccurrenceEntity.state]; the last three are final. */
object OccurrenceState {
    /** Its alarm is set. */
    const val ARMED = "ARMED"

    /** It was due, and Today still asks about it. */
    const val FIRED = "FIRED"

    /** It was answered, or its day is over. */
    const val RESOLVED = "RESOLVED"

    /** Its deadline passed without an answer. */
    const val ABANDONED = "ABANDONED"

    /** There was nothing left to ask when it was due. */
    const val SUPPRESSED = "SUPPRESSED"

    val OPEN = setOf(ARMED, FIRED)
}
