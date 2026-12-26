package hu.repassylaszlo.tawa.domain

import kotlin.time.Instant
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

private const val DAYS_IN_WEEK = 7
private const val MINUTES_PER_HOUR = 60

fun LocalDate.plusDays(days: Long): LocalDate = plus(days, DateTimeUnit.DAY)

fun LocalDate.minusDays(days: Long): LocalDate = minus(days, DateTimeUnit.DAY)

/** The first day of its week, which begins on [firstDay]. */
fun LocalDate.startOfWeek(firstDay: DayOfWeek): LocalDate =
    minusDays((dayOfWeek.isoDayNumber - firstDay.isoDayNumber).mod(DAYS_IN_WEEK).toLong())

/** What the clocks of [zone] show at this moment. */
fun Instant.at(zone: TimeZone): LocalDateTime = toLocalDateTime(zone)

/** Minutes since midnight, as the clock shows them. */
val LocalDateTime.minuteOfDay: Int get() = hour * MINUTES_PER_HOUR + minute
