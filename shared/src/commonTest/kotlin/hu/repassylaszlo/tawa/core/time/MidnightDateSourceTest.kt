package hu.repassylaszlo.tawa.core.time

import io.mockk.every
import io.mockk.mockk
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

private val ZONE: ZoneId = ZoneId.of("UTC")

@OptIn(ExperimentalCoroutinesApi::class)
class MidnightDateSourceTest {
    private class FakeTimeProvider(var instant: Instant, private val zone: ZoneId) : TimeProvider {
        override fun now(): Instant = instant
        override fun today(): LocalDate = LocalDate.ofInstant(instant, zone)
        override fun zone(): ZoneId = zone
    }

    @Test
    fun `each emission re-reads today and re-anchors the delay, rather than counting a fixed 24h`() = runTest {
        val day1Start = LocalDate.of(2026, 9, 1).atStartOfDay(ZONE).toInstant()
        val provider = FakeTimeProvider(day1Start, ZONE)
        val source = SelfReschedulingCurrentDateSource(provider)
        val emissions = mutableListOf<LocalDate>()
        val job = launch { source.dates().collect { emissions.add(it) } }
        runCurrent()

        assertEquals(listOf(LocalDate.of(2026, 9, 1)), emissions)

        provider.instant = LocalDate.of(2026, 9, 2).atStartOfDay(ZONE).toInstant()
        advanceTimeBy(Duration.ofDays(1).toMillis())
        runCurrent()
        assertEquals(listOf(LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 2)), emissions)

        provider.instant = LocalDate.of(2026, 9, 3).atStartOfDay(ZONE).toInstant()
        advanceTimeBy(Duration.ofDays(1).toMillis())
        runCurrent()
        assertEquals(
            listOf(LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 2), LocalDate.of(2026, 9, 3)),
            emissions,
        )

        job.cancel()
    }

    @Test
    fun `a late wake-up after simulated sleep emits the true current date once, never plusDays(1)`() = runTest {
        val day1Start = LocalDate.of(2026, 9, 1).atStartOfDay(ZONE).toInstant()
        val provider = FakeTimeProvider(day1Start, ZONE)
        val source = SelfReschedulingCurrentDateSource(provider)
        val emissions = mutableListOf<LocalDate>()
        val job = launch { source.dates().collect { emissions.add(it) } }
        runCurrent()
        assertEquals(listOf(LocalDate.of(2026, 9, 1)), emissions)

        // `delay()` stands still while the phone sleeps: the loop wakes up two days later.
        provider.instant = day1Start.plus(Duration.ofDays(2)).plusSeconds(300)
        advanceTimeBy(Duration.ofDays(1).toMillis())
        runCurrent()

        assertEquals(
            listOf(LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 3)),
            emissions,
            "the late tick must emit the true current date directly, never an assumed plusDays(1)" +
                " nor a duplicate/missing emission for the skipped day",
        )

        job.cancel()
    }

    @Test
    fun `a refresh emits the new day before the delay has elapsed, and waits for the next midnight from there`() =
        runTest {
            val day1Start = LocalDate.of(2026, 9, 1).atStartOfDay(ZONE).toInstant()
            val provider = FakeTimeProvider(day1Start, ZONE)
            val source = SelfReschedulingCurrentDateSource(provider)
            val emissions = List(2) { mutableListOf<LocalDate>() }
            val jobs = emissions.map { launch { source.dates().collect(it::add) } }
            runCurrent()

            // The phone slept over midnight, and is unlocked in the morning: no time has passed for `delay()`.
            provider.instant = day1Start.plus(Duration.ofHours(24 + 7))
            source.refresh()
            runCurrent()
            val seen = listOf(LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 2))
            assertEquals(listOf(seen, seen), emissions, "every screen has to get the new day")

            provider.instant = day1Start.plus(Duration.ofDays(2))
            advanceTimeBy(Duration.ofHours(17).toMillis())
            runCurrent()
            assertEquals(seen + LocalDate.of(2026, 9, 3), emissions.first(), "the wait must start again at the refresh")

            jobs.forEach { it.cancel() }
        }

    @Test
    fun `a delay clamped to zero at exact midnight applies a positive floor instead of spinning`() = runTest {
        // The clock is past its own midnight, so the delay would be zero, and the loop would spin without a floor.
        val provider = mockk<TimeProvider>()
        every { provider.zone() } returns ZONE
        every { provider.today() } returns LocalDate.of(2026, 9, 2)
        every { provider.now() } returns LocalDate.of(2026, 9, 5).atStartOfDay(ZONE).toInstant()
        val source = SelfReschedulingCurrentDateSource(provider)
        val emissions = mutableListOf<LocalDate>()
        val job = launch { source.dates().collect { emissions.add(it) } }
        runCurrent()
        assertEquals(1, emissions.size)

        advanceTimeBy(MIN_DELAY_FLOOR_MS - 1)
        runCurrent()
        assertEquals(1, emissions.size, "the floor must gate the next emission, not delay(0)")

        advanceTimeBy(1)
        runCurrent()
        assertEquals(2, emissions.size)

        job.cancel()
    }
}
