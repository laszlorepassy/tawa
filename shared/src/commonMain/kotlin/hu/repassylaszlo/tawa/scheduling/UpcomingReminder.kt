package hu.repassylaszlo.tawa.scheduling

import hu.repassylaszlo.tawa.core.data.Daos
import hu.repassylaszlo.tawa.core.data.mapper.toDomain
import hu.repassylaszlo.tawa.core.time.TimeProvider
import hu.repassylaszlo.tawa.domain.plusDays
import hu.repassylaszlo.tawa.domain.progressOn
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** One reminder that is still to ring. */
data class UpcomingReminder(val at: Instant, val practiceName: String)

/**
 * The reminders of today and the next [days] - 1 days that are still to ring, the earliest first: for a platform that
 * has to tell somebody else the times in advance, further than [OccurrencePlanner] arms them. As at the time of a
 * reminder, one that is answered, or whose day's goal is met, is not among them.
 */
suspend fun upcomingReminders(daos: Daos, timeProvider: TimeProvider, days: Int): List<UpcomingReminder> {
    val now = timeProvider.now()
    val dates = (0L until days).map(timeProvider.today()::plusDays)
    val zone = timeProvider.zone()
    val practices = daos.practiceDao.findAllSnapshot().filterNot { it.archived }
    return practices.flatMap { practice ->
        val slots = daos.reminderSlotDao.findByPracticeId(practice.id).filter { it.enabled }
        val goal = practice.toDomain().goal
        dates.flatMap { date ->
            val entries = daos.entryDao.findByPracticeAndDate(practice.id, date.toString())
            val isMet = goal.progressOn(date, entries.map { it.toDomain() }).met
            slots.filterNot { isMet || entries.answerSlot(it.id) }
                .map { UpcomingReminder(resolveOccurrenceInstant(date, it.minuteOfDay, zone), practice.name) }
        }
    }.filter { it.at > now }.sortedBy { it.at }
}

/** Reminders closer together than this get one push, at the last of them: it spares the relay. */
private val PUSH_GROUP = 5.minutes

/** The times a relay is to push at, of the [times] of the reminders, the earliest first. */
fun pushTimes(times: List<Instant>): List<Instant> {
    val result = mutableListOf<Instant>()
    var first: Instant? = null
    times.forEach {
        if (first?.let { start -> it - start <= PUSH_GROUP } == true) {
            result[result.lastIndex] = it
        } else {
            first = it
            result += it
        }
    }
    return result
}
