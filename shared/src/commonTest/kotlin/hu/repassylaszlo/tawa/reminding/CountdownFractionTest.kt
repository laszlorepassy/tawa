package hu.repassylaszlo.tawa.reminding

import kotlin.test.Test
import kotlin.test.assertEquals

class CountdownFractionTest {
    @Test
    fun `the ring is full at the start and empties evenly`() {
        assertEquals(1f, countdownFraction(300_000, minutes = 5))
        assertEquals(0.5f, countdownFraction(150_000, minutes = 5))
        assertEquals(0f, countdownFraction(0, minutes = 5))
    }

    @Test
    fun `a clock that was set back does not overfill it`() = assertEquals(1f, countdownFraction(400_000, minutes = 5))

    @Test
    fun `a sitting of unknown length has an empty ring`() = assertEquals(0f, countdownFraction(1_000, minutes = 0))
}
