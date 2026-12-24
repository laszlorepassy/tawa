package hu.repassylaszlo.tawa.domain

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val DAY = LocalDate.of(2026, 12, 23)
private val TIME = Instant.parse("2026-12-23T18:30:05Z")
private val INSTALLED = AppBuild(DAY, TIME)
private val REBUILT = AppBuild(DAY, TIME.plusSeconds(60))
private val NEWER = AppBuild(LocalDate.of(2027, 1, 2), TIME.plus(Duration.ofDays(10)))

class UpdateCheckTest {
    @Test
    fun `a build is a date, with or without a time`() {
        assertEquals(INSTALLED, buildOf("2026-12-23", "2026-12-23T18:30:05Z"))
        for (time in listOf("", "today", "2026-12-23", "2026-12-23T25:00:00Z")) {
            assertEquals(AppBuild(DAY), buildOf("2026-12-23", time), time)
        }
        for (text in listOf("", "1.0", "2026-13-01", "2026-12-23-debug")) assertNull(buildOf(text), text)
        for (build in listOf(INSTALLED, AppBuild(DAY))) assertEquals(build, buildOf(build.toString()))
    }

    @Test
    fun `the build is read from the title and the notes of a release`() {
        val notes = "Version 2026-12-23, built locally from 1f8efeb on 2026-12-23 19:30."
        assertEquals(AppBuild(DAY), releasedBuild("Tawa 2026-12-23", notes))
        for (end in listOf("", "\n", "\r\n\r\ntawa.apk: built from 1f8efeb.")) {
            val stamped = "$notes\n\nBuild time: 2026-12-23T18:30:05Z$end"
            assertEquals(INSTALLED, releasedBuild("Tawa 2026-12-23", stamped))
            assertNull(releasedBuild("Latest build", stamped))
        }
        assertEquals(AppBuild(DAY), releasedBuild("Tawa 2026-12-23", "Build time: soon"))
        for (title in listOf("", "Latest build", "2026-12-23", "Tawa 2026-02-30", "Tawa 2026-12-23 beta")) {
            assertNull(releasedBuild(title, ""), title)
        }
    }

    @Test
    fun `it looks every two hours, and at every start`() {
        val check = UpdateCheck(lastLook = TIME)
        assertTrue(UpdateCheck().isDue(INSTALLED, TIME))
        assertFalse(check.isDue(INSTALLED, TIME))
        assertFalse(check.isDue(INSTALLED, TIME.plus(Duration.ofMinutes(119))))
        assertTrue(check.isDue(INSTALLED, TIME.plus(Duration.ofHours(2))))
        assertTrue(check.isDue(INSTALLED, TIME, isStarting = true))
        // The clock was ahead when it last looked.
        assertTrue(check.isDue(INSTALLED, TIME.minusSeconds(1)))
    }

    @Test
    fun `it does not look when turned off or without a version`() {
        assertFalse(UpdateCheck(isOn = false).isDue(INSTALLED, TIME, isStarting = true))
        assertFalse(UpdateCheck().isDue(null, TIME, isStarting = true))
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
    fun `a later build of the same version is offered`() {
        assertEquals(REBUILT, UpdateCheck(latest = REBUILT).offer(INSTALLED))
        assertNull(UpdateCheck(latest = INSTALLED).offer(REBUILT))
    }

    @Test
    fun `the version counts before the time`() {
        // Tomorrow's date, given to publish.py today.
        val tomorrow = AppBuild(DAY.plusDays(1), TIME.minusSeconds(60))
        assertEquals(tomorrow, UpdateCheck(latest = tomorrow).offer(INSTALLED))
        assertNull(UpdateCheck(latest = REBUILT).offer(tomorrow))
    }

    @Test
    fun `without both times only the versions are compared`() {
        assertNull(UpdateCheck(latest = REBUILT).offer(AppBuild(DAY)))
        assertNull(UpdateCheck(latest = AppBuild(DAY)).offer(INSTALLED))
        assertEquals(NEWER, UpdateCheck(latest = NEWER).offer(AppBuild(DAY)))
        val noTime = AppBuild(NEWER.version)
        assertEquals(noTime, UpdateCheck(latest = noTime).offer(INSTALLED))
    }

    @Test
    fun `a closed notice comes back only for a still newer build`() {
        assertNull(UpdateCheck(latest = NEWER, dismissed = NEWER).offer(INSTALLED))
        val next = AppBuild(NEWER.version.plusDays(1))
        assertEquals(next, UpdateCheck(latest = next, dismissed = NEWER).offer(INSTALLED))
        val rebuilt = AppBuild(NEWER.version, NEWER.time?.plusSeconds(60))
        assertEquals(rebuilt, UpdateCheck(latest = rebuilt, dismissed = NEWER).offer(INSTALLED))
    }

    @Test
    fun `a notice closed by an app that knew no times does not hide a later build of the version installed since`() {
        assertEquals(REBUILT, UpdateCheck(latest = REBUILT, dismissed = AppBuild(DAY)).offer(INSTALLED))
    }
}
