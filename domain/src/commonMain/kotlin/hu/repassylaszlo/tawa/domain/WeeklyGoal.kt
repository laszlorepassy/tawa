package hu.repassylaszlo.tawa.domain

import hu.repassylaszlo.tawa.domain.model.DailyGoal
import hu.repassylaszlo.tawa.domain.model.Entry
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate

private const val LAST_DAY_OF_WEEK = 6L

/** How one week stands against its goal: on [done] days (not capped) of [target]. */
data class WeekProgress(val done: Int, val target: Int) {
    val met: Boolean get() = done >= target
}

/** The week of a weekly goal that [this] day is in: Monday to Sunday. */
fun LocalDate.goalWeek(): ClosedRange<LocalDate> {
    val monday = startOfWeek(DayOfWeek.MONDAY)
    return monday..monday.plusDays(LAST_DAY_OF_WEEK)
}

/** A day counts once it meets this goal, however many sittings it has beyond that. */
fun DailyGoal.weekProgressOn(date: LocalDate, days: Int, entries: List<Entry>): WeekProgress {
    val week = date.goalWeek()
    val done = entries.filter { it.date in week }.groupBy { it.date }.count { (day, ofDay) ->
        progressOn(day, ofDay).met
    }
    return WeekProgress(done = done, target = days)
}
