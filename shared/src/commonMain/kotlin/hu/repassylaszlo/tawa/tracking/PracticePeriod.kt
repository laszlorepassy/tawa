package hu.repassylaszlo.tawa.tracking

import hu.repassylaszlo.tawa.domain.plusDays
import hu.repassylaszlo.tawa.domain.startOfWeek
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.yearMonth

private const val DAYS_IN_WEEK = 7L

/** What was done from [first] to [last], a week or a month; each practice has all its sittings and malas of them. */
data class PracticePeriod(val first: LocalDate, val last: LocalDate, val practices: List<PracticeOfDay>)

/** The weeks with something done, in the order of [days]; a week begins on [firstDay]. */
fun practiceWeeks(days: List<PracticeDay>, firstDay: DayOfWeek): List<PracticePeriod> =
    days.groupBy { it.date.startOfWeek(firstDay) }
        .map { (first, ofWeek) -> PracticePeriod(first, first.plusDays(DAYS_IN_WEEK - 1), totals(ofWeek)) }

/** The months with something done, in the order of [days]. */
fun practiceMonths(days: List<PracticeDay>): List<PracticePeriod> =
    days.groupBy { it.date.yearMonth }
        .map { (month, ofMonth) -> PracticePeriod(month.firstDay, month.lastDay, totals(ofMonth)) }

private fun totals(days: List<PracticeDay>): List<PracticeOfDay> =
    days.flatMap { it.practices }.groupBy { it.practiceId }.entries.sortedBy { it.key }.map { (_, ofPractice) ->
        ofPractice.first().copy(
            sittings = ofPractice.flatMap { it.sittings },
            malas = ofPractice.sumOf { it.malas },
        )
    }

/** The rows of a month's calendar: whole weeks from [firstDay], `null` where a day belongs to another month. */
fun calendarWeeks(month: YearMonth, firstDay: DayOfWeek): List<List<LocalDate?>> {
    val start = month.firstDay.startOfWeek(firstDay)
    return generateSequence(start) { it.plusDays(DAYS_IN_WEEK) }
        .takeWhile { it <= month.lastDay }
        .map { week -> DayOfWeek.entries.indices.map { week.plusDays(it.toLong()) } }
        .map { week -> week.map { day -> day.takeIf { it.yearMonth == month } } }
        .toList()
}
