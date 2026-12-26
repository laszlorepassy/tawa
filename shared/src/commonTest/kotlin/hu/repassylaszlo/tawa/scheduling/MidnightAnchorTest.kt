package hu.repassylaszlo.tawa.scheduling

import hu.repassylaszlo.tawa.core.time.TimeProvider
import hu.repassylaszlo.tawa.core.time.millisUntilNextMidnight
import hu.repassylaszlo.tawa.domain.at
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.atTime
import kotlinx.datetime.toInstant

private val MADRID: TimeZone = TimeZone.of("Europe/Madrid")
private val SPRING_FORWARD = LocalDate(2026, 3, 29) // Europe/Madrid loses an hour at 02:00
private val FALL_BACK = LocalDate(2026, 10, 25) // Europe/Madrid gains an hour at 03:00

class MidnightAnchorTest {
    private fun timeProviderAt(instant: Instant, zone: TimeZone = MADRID): TimeProvider {
        val provider = mockk<TimeProvider>()
        every { provider.now() } returns instant
        every { provider.zone() } returns zone
        every { provider.today() } returns instant.at(zone).date
        return provider
    }

    private fun localStartOfDay(date: LocalDate, zone: TimeZone = MADRID): Instant =
        date.atStartOfDayIn(zone)

    @Test
    fun `a start just after midnight anchors on the next midnight, not the one already gone`() {
        val justAfterMidnight = LocalDate(2026, 9, 2).atTime(LocalTime(0, 5)).toInstant(MADRID)

        val delay = timeProviderAt(justAfterMidnight).millisUntilNextMidnight()

        assertEquals(23.hours.plus(55.minutes).inWholeMilliseconds, delay)
    }

    @Test
    fun `standing exactly on midnight anchors a full day ahead rather than zero`() {
        val delay = timeProviderAt(localStartOfDay(LocalDate(2026, 9, 2))).millisUntilNextMidnight()

        assertEquals(1.days.inWholeMilliseconds, delay)
    }

    @Test
    fun `the spring-forward day is 23 hours long and the anchor follows it`() {
        val delay = timeProviderAt(localStartOfDay(SPRING_FORWARD)).millisUntilNextMidnight()

        assertEquals(23.hours.inWholeMilliseconds, delay)
    }

    @Test
    fun `the fall-back day is 25 hours long and the anchor follows it`() {
        val delay = timeProviderAt(localStartOfDay(FALL_BACK)).millisUntilNextMidnight()

        assertEquals(25.hours.inWholeMilliseconds, delay)
    }

    /** `setInitialDelay` refuses a negative delay. */
    @Test
    fun `a clock already past its own next boundary clamps to zero`() {
        val provider = mockk<TimeProvider>()
        every { provider.now() } returns localStartOfDay(LocalDate(2026, 9, 5))
        every { provider.zone() } returns MADRID
        every { provider.today() } returns LocalDate(2026, 9, 2)

        assertEquals(0L, provider.millisUntilNextMidnight())
    }
}
