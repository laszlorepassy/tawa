package hu.repassylaszlo.tawa.scheduling

import hu.repassylaszlo.tawa.domain.plusDays
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

private val MADRID: TimeZone = TimeZone.of("Europe/Madrid")
private const val MINUTE_02_30 = 150
private const val MINUTE_08_00 = 480

class InstantResolverDaylightSavingTest {
    @Test
    fun `spring forward shifts a gap local time forward by the gap length, one calendar day unaffected`() {
        // 2026-03-29: clocks jump from 02:00 to 03:00, so 02:30 does not exist and rings at 03:30.
        val instant = resolveOccurrenceInstant(LocalDate(2026, 3, 29), MINUTE_02_30, MADRID)

        assertEquals(Instant.parse("2026-03-29T01:30:00Z"), instant)
    }

    @Test
    fun `fall back resolves the ambiguous local time to the earlier offset and fires exactly once`() {
        // 2026-10-25: clocks fall back from 03:00 to 02:00, so 02:30 comes twice and rings at the first.
        val instant = resolveOccurrenceInstant(LocalDate(2026, 10, 25), MINUTE_02_30, MADRID)

        val earlierOccurrence = Instant.parse("2026-10-25T00:30:00Z")
        val laterOccurrence = Instant.parse("2026-10-25T01:30:00Z")
        assertEquals(earlierOccurrence, instant)
        assertNotEquals(laterOccurrence, instant)
    }

    @Test
    fun `transition-week guard around spring forward never throws and stays within one day of expectation`() {
        assertNoThrowAcrossWeek(LocalDate(2026, 3, 26))
    }

    @Test
    fun `transition-week guard around fall back never throws and stays within one day of expectation`() {
        assertNoThrowAcrossWeek(LocalDate(2026, 10, 22))
    }

    /** Every day resolves, 24 hours after the day before, give or take the one hour of the change. */
    private fun assertNoThrowAcrossWeek(weekStart: LocalDate) {
        var previous: Instant? = null
        var date = weekStart
        repeat(DAYS_IN_WEEK) {
            val instant = resolveOccurrenceInstant(date, MINUTE_08_00, MADRID)
            previous?.let { prior ->
                val deltaSeconds = instant.epochSeconds - prior.epochSeconds
                val validDelta = deltaSeconds == ONE_DAY_SECONDS ||
                    deltaSeconds == ONE_DAY_SECONDS + ONE_HOUR_SECONDS ||
                    deltaSeconds == ONE_DAY_SECONDS - ONE_HOUR_SECONDS
                kotlin.test.assertTrue(validDelta, "unexpected delta $deltaSeconds s on $date")
            }
            previous = instant
            date = date.plusDays(1)
        }
    }

    private companion object {
        const val DAYS_IN_WEEK = 7
        const val ONE_DAY_SECONDS = 24L * 60 * 60
        const val ONE_HOUR_SECONDS = 60L * 60
    }
}
