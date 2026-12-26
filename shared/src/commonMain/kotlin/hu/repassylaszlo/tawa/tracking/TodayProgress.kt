package hu.repassylaszlo.tawa.tracking

import hu.repassylaszlo.tawa.domain.model.EntryStatus
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

private const val MINUTES_PER_HOUR = 60
private const val MINUTES_PER_DAY = 24 * MINUTES_PER_HOUR

/**
 * A practice's own line: [done] of its daily goal [target], and the earliest unanswered reminder time still ahead,
 * `null` once the goal is met or none is left (or the unanswered ones have no time).
 */
data class ReminderProgress(val done: Int, val target: Int, val nextMinuteOfDay: Int?)

/** How much of [date] is over, in minutes: all of a past day. */
fun minuteReached(date: LocalDate, now: Instant, zone: ZoneId): Int {
    val local = now.atZone(zone)
    val today = local.toLocalDate()
    return when {
        date < today -> MINUTES_PER_DAY
        date > today -> 0
        else -> local.hour * MINUTES_PER_HOUR + local.minute
    }
}

/**
 * Drives the "4 done · goal: 6 · next HH:MM" line under a practice's name. A reminder time is still next in its own
 * minute.
 */
fun reminderProgress(row: TodayPracticeRow, minuteNow: Int): ReminderProgress = ReminderProgress(
    done = row.done,
    target = row.goal.target,
    nextMinuteOfDay = row.slots.filter { it.status == EntryStatus.UNKNOWN }
        .mapNotNull { it.minuteOfDay }
        .filter { it >= minuteNow }
        .minOrNull()
        .takeUnless { row.goalMet },
)
