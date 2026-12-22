package hu.repassylaszlo.tawa.core.time

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

/** The one place in `:app` that reads the clock; everything else gets the time through this interface. */
interface TimeProvider {
    fun now(): Instant
    fun today(): LocalDate
    fun zone(): ZoneId
}

class SystemTimeProvider @Inject constructor() : TimeProvider {
    override fun now(): Instant = Instant.now()
    override fun today(): LocalDate = LocalDate.now(zone())
    override fun zone(): ZoneId = ZoneId.systemDefault()
}

/** Milliseconds from [TimeProvider.now] to the next local midnight, never negative. */
fun TimeProvider.millisUntilNextMidnight(): Long {
    val nextMidnight = today().plusDays(1).atStartOfDay(zone())
    return Duration.between(now(), nextMidnight.toInstant()).toMillis().coerceAtLeast(0)
}
