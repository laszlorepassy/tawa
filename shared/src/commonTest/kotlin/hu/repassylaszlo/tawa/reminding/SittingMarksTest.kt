package hu.repassylaszlo.tawa.reminding

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private const val MINUTE = 60_000L
private const val START = 1_000L

class SittingMarksTest {
    private fun minutes(length: Int, interval: IntervalGong, isPrepared: Boolean = false) =
        sittingMarks(START, length, interval, isPrepared).map { (it - START) / MINUTE.toDouble() }

    @Test
    fun `the gong comes at each interval but not with the end`() {
        assertEquals(emptyList(), minutes(30, IntervalGong.OFF))
        assertEquals(listOf(12.5), minutes(25, IntervalGong.HALFWAY))
        assertEquals(listOf(10.0, 20.0), minutes(30, IntervalGong.EVERY_10))
        assertEquals(listOf(10.0, 20.0, 30.0), minutes(31, IntervalGong.EVERY_10))
        assertEquals(emptyList(), minutes(10, IntervalGong.EVERY_10))
    }

    @Test
    fun `after a preparation the start is one of them`() {
        assertEquals(listOf(0.0), minutes(30, IntervalGong.OFF, isPrepared = true))
        assertEquals(listOf(0.0, 15.0), minutes(30, IntervalGong.HALFWAY, isPrepared = true))
    }

    @Test
    fun `the preparation is what is left beyond the length`() {
        assertEquals(20_000L, preparationLeft(5 * MINUTE + 20_000, minutes = 5))
        assertNull(preparationLeft(5 * MINUTE, minutes = 5))
        assertNull(preparationLeft(MINUTE, minutes = 5))
        assertNull(preparationLeft(9 * MINUTE, minutes = 5))
    }

    @Test
    fun `from an hour on the hours are written too`() {
        assertEquals(
            listOf("0:01", "59:59", "1:00:00", "3:00:00"),
            listOf(1L, 59 * MINUTE + 59_000, 60 * MINUTE, 180 * MINUTE).map(::countdownText),
        )
    }
}
