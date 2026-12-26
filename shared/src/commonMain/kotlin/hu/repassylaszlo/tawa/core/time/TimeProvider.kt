package hu.repassylaszlo.tawa.core.time

import hu.repassylaszlo.tawa.domain.at
import hu.repassylaszlo.tawa.domain.plusDays
import javax.inject.Inject
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn

/** The one place that reads the clock; everything else gets the time through this interface. */
interface TimeProvider {
    fun now(): Instant
    fun today(): LocalDate
    fun zone(): TimeZone
}

class SystemTimeProvider @Inject constructor() : TimeProvider {
    override fun now(): Instant = Clock.System.now()
    override fun today(): LocalDate = now().at(zone()).date
    override fun zone(): TimeZone = TimeZone.currentSystemDefault()
}

/** Milliseconds from [TimeProvider.now] to the next local midnight, never negative. */
fun TimeProvider.millisUntilNextMidnight(): Long {
    val nextMidnight = today().plusDays(1).atStartOfDayIn(zone())
    return (nextMidnight - now()).inWholeMilliseconds.coerceAtLeast(0)
}
