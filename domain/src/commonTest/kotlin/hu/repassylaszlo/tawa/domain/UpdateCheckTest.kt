package hu.repassylaszlo.tawa.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

private val DAY = LocalDate(2026, 12, 23)
private val TIME = Instant.parse("2026-12-23T18:30:05Z")
private val INSTALLED = AppBuild(DAY, TIME)
private val REBUILT = AppBuild(DAY, TIME.plus(60.seconds))
private val NEWER = AppBuild(LocalDate(2027, 1, 2), TIME.plus(10.days))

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
        assertFalse(check.isDue(INSTALLED, TIME.plus(119.minutes)))
        assertTrue(check.isDue(INSTALLED, TIME.plus(2.hours)))
        assertTrue(check.isDue(INSTALLED, TIME, isStarting = true))
        // The clock was ahead when it last looked.
        assertTrue(check.isDue(INSTALLED, TIME.minus(1.seconds)))
    }

    @Test
    fun `it does not look without a version`() {
        assertFalse(UpdateCheck().isDue(null, TIME, isStarting = true))
    }

    @Test
    fun `only a later version is offered`() {
        assertEquals(NEWER, UpdateCheck(latest = NEWER).offer(INSTALLED))
        assertNull(UpdateCheck(latest = INSTALLED).offer(INSTALLED))
        assertNull(UpdateCheck(latest = INSTALLED).offer(NEWER))
        assertNull(UpdateCheck().offer(INSTALLED))
        assertNull(UpdateCheck(latest = NEWER).offer(null))
    }

    @Test
    fun `a later build of the same version is offered`() {
        assertEquals(REBUILT, UpdateCheck(latest = REBUILT).offer(INSTALLED))
        assertNull(UpdateCheck(latest = INSTALLED).offer(REBUILT))
    }

    @Test
    fun `the version counts before the time`() {
        // Tomorrow's date, given to publish.sh today.
        val tomorrow = AppBuild(DAY.plusDays(1), TIME.minus(60.seconds))
        assertEquals(tomorrow, UpdateCheck(latest = tomorrow).offer(INSTALLED))
        assertNull(UpdateCheck(latest = REBUILT).offer(tomorrow))
    }

    @Test
    fun `it installs by itself two days after the upload`() {
        val check = UpdateCheck(latest = NEWER)
        val uploaded = TIME
        fun UpdateCheck.after(hours: Long) = isToInstall(INSTALLED, uploaded, uploaded.plus(hours.hours))
        assertFalse(check.after(47))
        assertTrue(check.after(48))
        assertFalse(check.copy(latest = INSTALLED).after(48))
        // The clock of the phone may be behind.
        assertFalse(check.after(-1))
    }

    @Test
    fun `a build whose notice an earlier run offered is installed at the next start, without the delay`() {
        val now = TIME.plus(1.hours)
        val offered = UpdateCheck(latest = NEWER, isOfferedBefore = true)
        assertTrue(offered.isToInstall(INSTALLED, now, now))
        // Only for a newer build.
        assertFalse(UpdateCheck(latest = INSTALLED, isOfferedBefore = true).isToInstall(INSTALLED, now, now))
        // A failed installation still waits for its period.
        assertFalse(offered.copy(lastTry = now.minus(5.hours)).isToInstall(INSTALLED, now, now))
        assertTrue(offered.copy(lastTry = now.minus(6.hours)).isToInstall(INSTALLED, now, now))
    }

    @Test
    fun `a build whose notice is only shown in this run waits for the delay`() {
        val now = TIME.plus(1.hours)
        assertFalse(UpdateCheck(latest = NEWER).isToInstall(INSTALLED, now, now))
    }

    @Test
    fun `a failed installation is tried again after six hours`() {
        val now = TIME.plus(3.days)
        fun isTriedAfter(hours: Long) = UpdateCheck(latest = NEWER, lastTry = now.minus(hours.hours))
            .isToInstall(INSTALLED, TIME, now)
        assertFalse(isTriedAfter(5))
        assertTrue(isTriedAfter(6))
        assertTrue(isTriedAfter(-1))
    }

    @Test
    fun `frequent releases do not put it off for ever`() {
        val now = TIME.plus(30.days)
        fun isInstalled(waiting: Long, uploaded: Long) =
            UpdateCheck(latest = NEWER, waitingSince = now.minus(waiting.days))
                .isToInstall(INSTALLED, now.minus(uploaded.hours), now)
        assertFalse(isInstalled(waiting = 6, uploaded = 24))
        assertTrue(isInstalled(waiting = 7, uploaded = 24))
        assertFalse(isInstalled(waiting = 7, uploaded = 23))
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
        val rebuilt = AppBuild(NEWER.version, NEWER.time?.plus(60.seconds))
        assertEquals(rebuilt, UpdateCheck(latest = rebuilt, dismissed = NEWER).offer(INSTALLED))
    }

    @Test
    fun `a notice closed by an app that knew no times does not hide a later build of the version installed since`() {
        assertEquals(REBUILT, UpdateCheck(latest = REBUILT, dismissed = AppBuild(DAY)).offer(INSTALLED))
    }
}
