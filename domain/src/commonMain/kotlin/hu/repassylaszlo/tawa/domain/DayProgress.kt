package hu.repassylaszlo.tawa.domain

import hu.repassylaszlo.tawa.domain.model.DailyGoal
import hu.repassylaszlo.tawa.domain.model.Entry
import hu.repassylaszlo.tawa.domain.model.EntryStatus
import hu.repassylaszlo.tawa.domain.model.PracticeType
import kotlinx.datetime.LocalDate

/** How one day stands against its goal: [done] sittings, malas or times (not capped) of [target]. */
data class DayProgress(val done: Int, val target: Int) {
    val met: Boolean get() = done >= target
}

/** The sittings, malas or times recorded in [entries], whatever their dates. */
fun DailyGoal.amountOf(entries: List<Entry>): Int {
    val completed = entries.filter { it.status == EntryStatus.COMPLETED }
    return when (type) {
        PracticeType.TIMED, PracticeType.UNTIMED -> completed.size
        PracticeType.COUNT -> completed.sumOf { it.value ?: 0 }
    }
}

fun DailyGoal.progressOn(date: LocalDate, entries: List<Entry>): DayProgress =
    DayProgress(done = amountOf(entries.filter { it.date == date }), target = target)
