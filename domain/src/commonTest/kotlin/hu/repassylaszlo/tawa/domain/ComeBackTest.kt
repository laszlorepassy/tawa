package hu.repassylaszlo.tawa.domain

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime

/** The come-back reminder: once, after the chosen number of whole days with nothing done. */
class ComeBackTest {
    private val today = LocalDate(2026, 12, 21)
    private val morning = LocalDateTime(today, LocalTime(9, 0))

    /** Three whole days lie between the last time and today. */
    private val atLimit = ComeBack(afterDays = 3, lastDone = today.minusDays(4), lastSounded = null, hasPractice = true)

    @Test
    fun `sounds exactly at the limit, not a day before`() {
        assertTrue(atLimit.isDue(morning))
        assertFalse(atLimit.copy(lastDone = today.minusDays(3)).isDue(morning))
    }

    @Test
    fun `sounds only once`() {
        val sounded = atLimit.copy(lastDone = today.minusDays(9), lastSounded = today.minusDays(5))
        assertFalse(sounded.isDue(morning))
    }

    @Test
    fun `can sound again once something was done since`() {
        assertTrue(atLimit.copy(lastSounded = today.minusDays(10)).isDue(morning))
        // Done later on the very day it sounded.
        assertTrue(atLimit.copy(lastSounded = today.minusDays(4)).isDue(morning))
    }

    @Test
    fun `newer activity brought by the sync silences it`() {
        assertFalse(atLimit.copy(lastDone = today.minusDays(1)).isDue(morning))
    }

    @Test
    fun `stays silent when off, without a practice, or before anything was done`() {
        assertFalse(atLimit.copy(afterDays = null).isDue(morning))
        assertFalse(atLimit.copy(hasPractice = false).isDue(morning))
        assertFalse(atLimit.copy(lastDone = null).isDue(morning))
    }

    @Test
    fun `waits for its time, and not into the night`() {
        assertFalse(atLimit.isDue(LocalDateTime(today, LocalTime(8, 59))))
        assertFalse(atLimit.isDue(LocalDateTime(today, LocalTime(21, 0))))
        assertTrue(atLimit.copy(minute = 1320).isDue(LocalDateTime(today, LocalTime(22, 0))))
    }
}
