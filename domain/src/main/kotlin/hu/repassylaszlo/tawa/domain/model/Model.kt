package hu.repassylaszlo.tawa.domain.model

import java.time.Instant
import java.time.LocalDate

/** The meditation countdown's length in minutes when a practice has not set its own, and its bounds. */
const val DEFAULT_TIMER_MINUTES = 5
const val MIN_TIMER_MINUTES = 1
const val MAX_TIMER_MINUTES = 180

/**
 * Bounds of [Practice.dailyGoal], and the most sittings a day the app suggests on its own: reminder times are
 * opportunities, so eight of them do not ask for eight sittings.
 */
const val MIN_DAILY_GOAL = 1
const val MAX_DAILY_GOAL = 108
const val MAX_SUGGESTED_DAILY_GOAL = 6

/** The highest [Practice.mantraGoal]. */
const val MAX_MANTRA_GOAL = 99_999_999

/**
 * What answering "Yes" means for a practice. [TIMED] starts the sitting's countdown and each "Yes" is one
 * sitting; [COUNT] (mantra accumulation) has no timer and asks for a number of malas instead, stored in
 * [Entry.value]; [UNTIMED] (a set of movements, for example) is only done or not done, and nobody asks how
 * long it took.
 */
enum class PracticeType { TIMED, COUNT, UNTIMED }

/**
 * A practice's goal for one day: [target] sittings for [PracticeType.TIMED], [target] malas for
 * [PracticeType.COUNT], and to do it [target] times for [PracticeType.UNTIMED].
 */
data class DailyGoal(val target: Int = MIN_DAILY_GOAL, val type: PracticeType = PracticeType.TIMED)

/** The goal offered for a practice with [reminderCount] reminder times a day. */
fun suggestedDailyGoal(reminderCount: Int): Int = reminderCount.coerceIn(MIN_DAILY_GOAL, MAX_SUGGESTED_DAILY_GOAL)

/** An [PracticeType.UNTIMED] practice is only done at its [reminderCount] reminder times, or once without any. */
fun highestDailyGoal(type: PracticeType, reminderCount: Int): Int =
    if (type == PracticeType.UNTIMED) reminderCount.coerceIn(MIN_DAILY_GOAL, MAX_DAILY_GOAL) else MAX_DAILY_GOAL

data class Practice(
    val id: Long,
    val name: String,
    val colorArgb: Int,
    val notes: String?,
    val archived: Boolean,
    val archivedAt: LocalDate?,
    val createdAt: Instant,
    val timerMinutes: Int = DEFAULT_TIMER_MINUTES,
    val practiceType: PracticeType = PracticeType.TIMED,
    val dailyGoal: Int = MIN_DAILY_GOAL,
    /** The mantras, not malas, to be said in all, as for a ngöndro; `null` without such a goal. */
    val mantraGoal: Int? = null,
) {
    val goal: DailyGoal get() = DailyGoal(dailyGoal, practiceType)
}

data class ReminderSlot(
    val id: Long,
    val practiceId: Long,
    val minuteOfDay: Int,
    val enabled: Boolean,
    /** The length of the sitting begun at this time; `null` for [Practice.timerMinutes]. */
    val timerMinutes: Int? = null,
)

enum class EntryStatus { COMPLETED, MISSED, SKIPPED, UNKNOWN }

data class Entry(
    val practiceId: Long,
    val date: LocalDate,
    val slotId: Long?,
    val status: EntryStatus,
    val value: Int? = null,
    val answeredAt: Instant? = null,
    /** The sitting's length; `null` when it is not known. */
    val minutes: Int? = null,
) {
    /**
     * A sitting stopped before its end: an extra entry that is [EntryStatus.SKIPPED], as nothing else writes
     * one. Its [minutes] count, but it is no sitting done and answers no reminder time.
     */
    val interrupted: Boolean get() = status == EntryStatus.SKIPPED && slotId != null && slotId < 0
}

/** [ALL_COMPLETED] means the day's goal is met, not that every reminder time was used. */
enum class DayStatus { ALL_COMPLETED, PARTIAL, ALL_SKIPPED, PENDING }
