package hu.repassylaszlo.tawa.tracking

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SittingMinutesTest {
    private val sittings = listOf(SittingLength(5, "7:00", 10), SittingLength(-1, null, null))

    @Test
    fun `only what was changed is saved, and an unknown length may stay unknown`() {
        assertEquals(emptyMap(), changedMinutes(sittings, listOf("10", "")))
        assertEquals(mapOf(-1L to 25), changedMinutes(sittings, listOf("10", "25")))
        assertEquals(mapOf(5L to 12, -1L to 1440), changedMinutes(sittings, listOf("12", "1440")))
    }

    @Test
    fun `what is no length cannot be saved`() {
        listOf("", "0", "1441", "x").forEach { assertNull(changedMinutes(sittings, listOf(it, "25")), it) }
    }
}
