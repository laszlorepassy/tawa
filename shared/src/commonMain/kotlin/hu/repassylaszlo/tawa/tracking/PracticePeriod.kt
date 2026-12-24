package hu.repassylaszlo.tawa.tracking

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

/** What was done from [first] to [last], a week or a month; each practice has all its sittings and malas of them. */
data class PracticePeriod(val first: LocalDate, val last: LocalDate, val practices: List<PracticeOfDay>)

/** The weeks with something done, in the order of [days]; a week begins on [firstDay]. */
fun practiceWeeks(days: List<PracticeDay>, firstDay: DayOfWeek): List<PracticePeriod> =
    days.groupBy { it.date.with(TemporalAdjusters.previousOrSame(firstDay)) }
        .map { (first, ofWeek) -> PracticePeriod(first, first.plusWeeks(1).minusDays(1), totals(ofWeek)) }

/** The months with something done, in the order of [days]. */
fun practiceMonths(days: List<PracticeDay>): List<PracticePeriod> =
    days.groupBy { YearMonth.from(it.date) }
        .map { (month, ofMonth) -> PracticePeriod(month.atDay(1), month.atEndOfMonth(), totals(ofMonth)) }

private fun totals(days: List<PracticeDay>): List<PracticeOfDay> =
    days.flatMap { it.practices }.groupBy { it.practiceId }.toSortedMap().values.map { ofPractice ->
        ofPractice.first().copy(
            sittings = ofPractice.flatMap { it.sittings },
            malas = ofPractice.sumOf { it.malas },
        )
    }

/** The rows of a month's calendar: whole weeks from [firstDay], `null` where a day belongs to another month. */
fun calendarWeeks(month: YearMonth, firstDay: DayOfWeek): List<List<LocalDate?>> {
    val start = month.atDay(1).with(TemporalAdjusters.previousOrSame(firstDay))
    return generateSequence(start) { it.plusWeeks(1) }
        .takeWhile { it <= month.atEndOfMonth() }
        .map { week -> DayOfWeek.entries.indices.map { week.plusDays(it.toLong()) } }
        .map { week -> week.map { day -> day.takeIf { YearMonth.from(it) == month } } }
        .toList()
}
