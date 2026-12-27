package hu.repassylaszlo.tawa.reminding

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val MINUTE = 60_000L
private const val START = 1_000_000_000L

private fun sitting(minutes: Int = 25, isFree: Boolean = false) = Sitting(
    endAt = START + minutes * MINUTE,
    boot = 0,
    minutes = minutes,
    date = "2026-12-27",
    startMinute = 600,
    isFree = isFree,
)

class SittingGapTest {
    @Test
    fun aQuickReopenContinuesTheSitting() {
        val running = sitting()
        val lastSign = START + 10 * MINUTE

        assertEquals(SittingAfterGap.Resume, sittingAfterGap(running, lastSign, nowMillis = lastSign + 30_000))
    }

    @Test
    fun theGraceEndsExactlyAtItsLengthAndNotAfter() {
        val running = sitting()
        val lastSign = START + 10 * MINUTE

        assertEquals(SittingAfterGap.Resume, sittingAfterGap(running, lastSign, nowMillis = lastSign + SITTING_GAP_MILLIS))
        assertTrue(sittingAfterGap(running, lastSign, nowMillis = lastSign + SITTING_GAP_MILLIS + 1) is SittingAfterGap.EndedAtLastSign)
    }

    @Test
    fun aClosedTabEndsTheSittingAtItsLastSignWithTheWholeMinutesSat() {
        val running = sitting(minutes = 25)
        // Ten minutes and a half were sat before the tab went away.
        val lastSign = START + 10 * MINUTE + 30_000

        val outcome = sittingAfterGap(running, lastSign, nowMillis = lastSign + 10 * MINUTE)

        assertEquals(SittingAfterGap.EndedAtLastSign(running.copy(minutes = 10, interrupted = true)), outcome)
    }

    @Test
    fun aSittingThatEndedBeforeTheTabWentAwayIsLeftToItsEnd() {
        val running = sitting(minutes = 25)
        val lastSign = running.endAt + 1_000

        assertEquals(SittingAfterGap.Resume, sittingAfterGap(running, lastSign, nowMillis = lastSign + 3 * MINUTE * 60))
    }

    @Test
    fun aSignFromBeforeThisSittingBeganIsNotItsLastSign() {
        // The sitting began at START; the sign is of an earlier sitting, five minutes before it.
        val running = sitting(minutes = 25)
        val staleSign = START - 5 * MINUTE

        val outcome = sittingAfterGap(running, staleSign, nowMillis = staleSign + 10 * MINUTE)

        // The stale sign does not end the sitting: it is not taken as the moment it stopped, so nothing is recorded as sat.
        assertEquals(SittingAfterGap.Resume, outcome)
    }

    @Test
    fun aSignAtTheStartOfTheSittingIsItsLastSign() {
        val running = sitting(minutes = 25)
        val sign = START

        val outcome = sittingAfterGap(running, sign, nowMillis = sign + 10 * MINUTE)

        assertEquals(SittingAfterGap.EndedAtLastSign(null), outcome)
    }

    @Test
    fun aFreeTimerIsEndedButNothingIsRecorded() {
        val running = sitting(isFree = true)
        val lastSign = START + 10 * MINUTE

        assertEquals(SittingAfterGap.EndedAtLastSign(null), sittingAfterGap(running, lastSign, nowMillis = lastSign + 10 * MINUTE))
    }

    @Test
    fun underAMinuteNothingIsRecorded() {
        val running = sitting()
        val lastSign = START + 30_000

        val outcome = sittingAfterGap(running, lastSign, nowMillis = lastSign + 10 * MINUTE)

        assertEquals(SittingAfterGap.EndedAtLastSign(null), outcome)
        assertNull((outcome as SittingAfterGap.EndedAtLastSign).kept)
    }
}
