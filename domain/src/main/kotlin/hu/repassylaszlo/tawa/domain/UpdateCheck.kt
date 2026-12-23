package hu.repassylaszlo.tawa.domain

import java.time.DateTimeException
import java.time.LocalDate

/** The titles publish.py gives the releases. */
private val RELEASE_TITLE = Regex("""Tawa (\d{4}-\d{2}-\d{2})""")

/** A version is the day it was built; `null` for what is not one, such as the empty one of a run from the source. */
fun versionOf(text: String): LocalDate? = try {
    LocalDate.parse(text)
} catch (_: DateTimeException) {
    null
}

/** The version in the title of a release, `Tawa 2026-12-23`. */
fun releasedVersion(title: String): LocalDate? =
    RELEASE_TITLE.matchEntire(title.trim())?.let { versionOf(it.groupValues[1]) }

/** What the app knows about newer versions of itself. */
data class UpdateCheck(
    /** Whether it may look for them at all. */
    val isOn: Boolean = true,
    /** The day it last looked, with or without success. */
    val lastDay: LocalDate? = null,
    /** The latest version it found. */
    val latest: LocalDate? = null,
    /** The version whose notice was closed. */
    val dismissed: LocalDate? = null,
) {
    /** Once a day at most. A run from the source has no version to compare. */
    fun isDue(installed: LocalDate?, today: LocalDate): Boolean = isOn && installed != null && lastDay != today

    /** The version to tell about, if there is one. A closed notice only comes back for a still newer version. */
    fun offer(installed: LocalDate?): LocalDate? = latest?.takeIf {
        isOn && installed != null && it > installed && (dismissed == null || it > dismissed)
    }
}
