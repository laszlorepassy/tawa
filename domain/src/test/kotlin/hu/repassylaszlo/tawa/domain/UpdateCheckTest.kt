package hu.repassylaszlo.tawa.domain

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val INSTALLED = LocalDate.of(2026, 12, 23)
private val NEWER = LocalDate.of(2027, 1, 2)

class UpdateCheckTest {
    @Test
    fun `a version is a date`() {
        assertEquals(INSTALLED, versionOf("2026-12-23"))
        for (text in listOf("", "1.0", "2026-13-01", "2026-12-23-debug")) assertNull(versionOf(text), text)
    }

    @Test
    fun `the version is read from the title of a release`() {
        assertEquals(INSTALLED, releasedVersion("Tawa 2026-12-23"))
        for (title in listOf("", "Latest build", "2026-12-23", "Tawa 2026-02-30", "Tawa 2026-12-23 beta")) {
            assertNull(releasedVersion(title), title)
        }
    }

    @Test
    fun `it looks once a day`() {
        val today = LocalDate.of(2026, 12, 24)
        assertTrue(UpdateCheck().isDue(INSTALLED, today))
        assertFalse(UpdateCheck(lastDay = today).isDue(INSTALLED, today))
        assertTrue(UpdateCheck(lastDay = today).isDue(INSTALLED, today.plusDays(1)))
        // The clock was ahead when it last looked.
        assertTrue(UpdateCheck(lastDay = today.plusYears(1)).isDue(INSTALLED, today))
    }

    @Test
    fun `it does not look when turned off or without a version`() {
        assertFalse(UpdateCheck(isOn = false).isDue(INSTALLED, NEWER))
        assertFalse(UpdateCheck().isDue(null, NEWER))
    }

    @Test
    fun `only a later version is offered`() {
        assertEquals(NEWER, UpdateCheck(latest = NEWER).offer(INSTALLED))
        assertNull(UpdateCheck(latest = INSTALLED).offer(INSTALLED))
        assertNull(UpdateCheck(latest = INSTALLED).offer(NEWER))
        assertNull(UpdateCheck().offer(INSTALLED))
        assertNull(UpdateCheck(latest = NEWER).offer(null))
        assertNull(UpdateCheck(isOn = false, latest = NEWER).offer(INSTALLED))
    }

    @Test
    fun `a closed notice comes back only for a still newer version`() {
        assertNull(UpdateCheck(latest = NEWER, dismissed = NEWER).offer(INSTALLED))
        val next = NEWER.plusDays(1)
        assertEquals(next, UpdateCheck(latest = next, dismissed = NEWER).offer(INSTALLED))
    }
}
