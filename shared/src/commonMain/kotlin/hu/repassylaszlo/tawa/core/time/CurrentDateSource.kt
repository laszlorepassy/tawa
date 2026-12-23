package hu.repassylaszlo.tawa.core.time

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

interface CurrentDateSource {
    /** The current local date, re-emitted every time local midnight is crossed. Never completes. */
    fun dates(): Flow<LocalDate>

    /** The present date, for a first value before anything is collected. */
    fun today(): LocalDate

    fun zone(): ZoneId

    /** The present instant, which decides whether a reminder time has passed. */
    fun now(): Instant
}

/**
 * Every emission is [TimeProvider.today] read at that moment, and every delay is computed anew, so a changed clock or
 * zone, or a day of 23 or 25 hours, cannot shift the days.
 */
class SelfReschedulingCurrentDateSource @Inject constructor(
    private val timeProvider: TimeProvider,
) : CurrentDateSource {
    override fun dates(): Flow<LocalDate> = flow {
        while (true) {
            emit(timeProvider.today())
            delay(timeProvider.millisUntilNextMidnight().coerceAtLeast(MIN_DELAY_FLOOR_MS))
        }
    }

    override fun today(): LocalDate = timeProvider.today()

    override fun zone(): ZoneId = timeProvider.zone()

    override fun now(): Instant = timeProvider.now()
}

/** The shortest wait, so that a wake-up just before midnight cannot spin. */
internal const val MIN_DELAY_FLOOR_MS = 1_000L
