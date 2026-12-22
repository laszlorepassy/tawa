package hu.repassylaszlo.tawa.scheduling

import hu.repassylaszlo.tawa.core.time.TimeProvider
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class FakeTimeProvider(var instant: Instant, private val zoneId: ZoneId = ZoneId.of("UTC")) : TimeProvider {
    override fun now(): Instant = instant

    /** `LocalDate.ofInstant` needs API 34. */
    override fun today(): LocalDate = instant.atZone(zoneId).toLocalDate()

    override fun zone(): ZoneId = zoneId
}
