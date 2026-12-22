package hu.repassylaszlo.tawa.tracking

import hu.repassylaszlo.tawa.domain.model.EntryStatus

/** Today's header progress: [answered] practices out of [total] shown for the day. */
data class TodayProgress(val answered: Int, val total: Int) {
    /** The progress bar's fill, `0f` when nothing is shown rather than a division by zero. */
    val fraction: Float get() = if (total == 0) 0f else answered.toFloat() / total
}

/**
 * The header's "N of M": M is every practice shown for the day, N those whose day is settled
 * ([TodayPracticeRow.settled]): the daily goal is met, or no reminder time is left to answer.
 */
fun todayProgress(rows: List<TodayPracticeRow>): TodayProgress =
    TodayProgress(
        answered = rows.count { it.settled },
        total = rows.size,
    )

/**
 * A practice's own line: [done] of its daily goal [target], and the earliest still unanswered reminder time,
 * `null` once the goal is met or none is left (or the unanswered ones have no time).
 */
data class ReminderProgress(val done: Int, val target: Int, val nextMinuteOfDay: Int?)

/** Drives the "4/6 · next HH:MM" line under a practice's name. */
fun reminderProgress(row: TodayPracticeRow): ReminderProgress = ReminderProgress(
    done = row.done,
    target = row.goal.target,
    nextMinuteOfDay = row.slots.filter { it.status == EntryStatus.UNKNOWN }
        .mapNotNull { it.minuteOfDay }
        .minOrNull()
        .takeUnless { row.goalMet },
)
