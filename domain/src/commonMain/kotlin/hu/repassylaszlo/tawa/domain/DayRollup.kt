package hu.repassylaszlo.tawa.domain

import hu.repassylaszlo.tawa.domain.model.DailyGoal
import hu.repassylaszlo.tawa.domain.model.DayStatus
import hu.repassylaszlo.tawa.domain.model.Entry
import hu.repassylaszlo.tawa.domain.model.EntryStatus
import kotlinx.datetime.LocalDate

fun rollupDay(date: LocalDate, goal: DailyGoal, entries: List<Entry>): DayStatus {
    val progress = goal.progressOn(date, entries)
    val onDate = entries.filter { it.date == date && !it.interrupted }
    return when {
        progress.met -> DayStatus.ALL_COMPLETED
        progress.done > 0 -> DayStatus.PARTIAL
        onDate.isNotEmpty() && onDate.all { it.status == EntryStatus.SKIPPED } -> DayStatus.ALL_SKIPPED
        else -> DayStatus.PENDING
    }
}
