package hu.repassylaszlo.tawa.scheduling

import hu.repassylaszlo.tawa.core.time.TimeProvider
import hu.repassylaszlo.tawa.domain.at
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

class FakeTimeProvider(var instant: Instant, private val zoneId: TimeZone = TimeZone.UTC) : TimeProvider {
    override fun now(): Instant = instant

    override fun today(): LocalDate = instant.at(zoneId).date

    override fun zone(): TimeZone = zoneId
}
