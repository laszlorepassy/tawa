package hu.repassylaszlo.tawa.scheduling

import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.toInstant

private const val SECONDS_PER_MINUTE = 60

/** The moment a reminder time of [LocalDate] rings. */
fun resolveOccurrenceInstant(date: LocalDate, minuteOfDay: Int, zone: TimeZone): Instant {
    val time = LocalTime.fromSecondOfDay(minuteOfDay * SECONDS_PER_MINUTE)
    return date.atTime(time).toInstant(zone)
}
