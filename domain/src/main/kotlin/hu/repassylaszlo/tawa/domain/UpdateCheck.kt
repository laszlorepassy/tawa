package hu.repassylaszlo.tawa.domain

import java.time.DateTimeException
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

/** The titles publish.py gives the releases. The apps from before the build times read only these. */
private val RELEASE_TITLE = Regex("""Tawa (\d{4}-\d{2}-\d{2})""")

/** The line publish.py writes into the notes of the releases. */
private val BUILD_TIME = Regex("""^Build time: (\S+)\s*$""", RegexOption.MULTILINE)

private val LOOK_PERIOD: Duration = Duration.ofHours(2)

/**
 * A build of the app. Its [version] is a date. [time] tells the builds of the same version apart; publish.py gives the
 * same one to all the files of a release, and other builds have none.
 */
data class AppBuild(val version: LocalDate, val time: Instant? = null) {
    /** Of the same version, only a known later time makes it newer. */
    fun isNewerThan(other: AppBuild): Boolean = when {
        version != other.version -> version > other.version
        time == null || other.time == null -> false
        else -> time > other.time
    }

    /** What [buildOf] reads back. */
    override fun toString(): String = listOfNotNull(version, time).joinToString(" ")
}

private fun <T> parsed(parse: () -> T): T? = try {
    parse()
} catch (_: DateTimeException) {
    null
}

/** `null` if [version] is not a date, such as the empty one of a run from the source. */
fun buildOf(version: String, time: String): AppBuild? =
    parsed { LocalDate.parse(version) }?.let { date -> AppBuild(date, parsed { Instant.parse(time) }) }

/** Reads what [AppBuild.toString] wrote, or a date alone. */
fun buildOf(text: String): AppBuild? = buildOf(text.substringBefore(' '), text.substringAfter(' ', ""))

/** The build in a release with this title, `Tawa 2026-12-23`, and [notes]. */
fun releasedBuild(title: String, notes: String): AppBuild? = RELEASE_TITLE.matchEntire(title.trim())?.let {
    buildOf(it.groupValues[1], BUILD_TIME.find(notes)?.groupValues?.get(1).orEmpty())
}

/** What the app knows about newer versions of itself. */
data class UpdateCheck(
    /** Whether it may look for them at all. */
    val isOn: Boolean = true,
    /** When it last looked, with or without success. */
    val lastLook: Instant? = null,
    /** The latest build it found. */
    val latest: AppBuild? = null,
    /** The build whose notice was closed. */
    val dismissed: AppBuild? = null,
) {
    /** At every start, and then every two hours. A run from the source has no version to compare. */
    fun isDue(installed: AppBuild?, now: Instant, isStarting: Boolean = false): Boolean {
        // The clock may have been ahead when it last looked.
        val isFresh = lastLook != null && lastLook <= now && Duration.between(lastLook, now) < LOOK_PERIOD
        return isOn && installed != null && (isStarting || !isFresh)
    }

    /** The build to tell about, if there is one. A closed notice only comes back for a still newer build. */
    fun offer(installed: AppBuild?): AppBuild? {
        if (!isOn || installed == null || latest?.isNewerThan(installed) != true) return null
        // A notice closed before this build was installed says nothing about the later ones.
        val closed = dismissed?.takeIf { it.isNewerThan(installed) }
        return latest.takeIf { closed == null || it.isNewerThan(closed) }
    }
}
