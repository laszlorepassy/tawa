package hu.repassylaszlo.tawa.scheduling

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

private const val SECONDS_PER_MINUTE = 60L

/** The moment a reminder time of [LocalDate] rings. */
fun resolveOccurrenceInstant(date: LocalDate, minuteOfDay: Int, zone: ZoneId): Instant {
    val time = LocalTime.ofSecondOfDay(minuteOfDay * SECONDS_PER_MINUTE)
    return ZonedDateTime.of(date, time, zone).toInstant()
}
