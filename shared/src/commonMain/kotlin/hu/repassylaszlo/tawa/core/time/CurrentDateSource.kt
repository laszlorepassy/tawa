package hu.repassylaszlo.tawa.core.time

import javax.inject.Inject
import kotlin.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

interface CurrentDateSource {
    /** The current local date, re-emitted at every local midnight and every [refresh]. Never completes. */
    fun dates(): Flow<LocalDate>

    /**
     * Makes [dates] look at the clock again. For the moments when its own wait for midnight cannot be trusted: the
     * device may have slept, or the clock or the zone may have been set.
     */
    fun refresh()

    /** The present date, for a first value before anything is collected. */
    fun today(): LocalDate

    fun zone(): TimeZone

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
    private val refreshes = MutableStateFlow(0)

    /** `delay()` stands still while a phone sleeps, which is why [refresh] starts the wait again. */
    @OptIn(ExperimentalCoroutinesApi::class)
    override fun dates(): Flow<LocalDate> = refreshes.transformLatest {
        while (true) {
            emit(timeProvider.today())
            delay(timeProvider.millisUntilNextMidnight().coerceAtLeast(MIN_DELAY_FLOOR_MS))
        }
    }

    override fun refresh() = refreshes.update { it + 1 }

    override fun today(): LocalDate = timeProvider.today()

    override fun zone(): TimeZone = timeProvider.zone()

    override fun now(): Instant = timeProvider.now()
}

/** The shortest wait, so that a wake-up just before midnight cannot spin. */
internal const val MIN_DELAY_FLOOR_MS = 1_000L
