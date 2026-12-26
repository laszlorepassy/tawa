package hu.repassylaszlo.tawa.scheduling

import hu.repassylaszlo.tawa.core.data.Daos
import hu.repassylaszlo.tawa.core.data.dao.EntryDao
import hu.repassylaszlo.tawa.core.data.entity.EntryEntity
import hu.repassylaszlo.tawa.core.data.entity.OccurrenceState
import hu.repassylaszlo.tawa.core.data.entity.PracticeEntity
import hu.repassylaszlo.tawa.core.data.entity.ReminderOccurrenceEntity
import hu.repassylaszlo.tawa.core.di.ResolveDeadlineHours
import hu.repassylaszlo.tawa.core.time.TimeProvider
import hu.repassylaszlo.tawa.domain.plusDays
import javax.inject.Inject
import kotlin.time.Duration.Companion.hours
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

/** How many days after today are armed in advance. */
private const val HORIZON_DAYS = 3L

/** One reminder time of one practice, resolved in one zone. */
private data class SlotPlan(val practiceId: Long, val slotId: Long, val minuteOfDay: Int, val zone: TimeZone)

/**
 * One practice's entries by date, each day read once: every reminder time walks the same days, and
 * [OccurrencePlanner.replanAll] runs whenever the app comes to the front.
 */
private class AnsweredSlots(private val entryDao: EntryDao, private val practiceId: Long) {
    private val byDate = mutableMapOf<String, List<EntryEntity>>()

    suspend fun answers(slotId: Long, dateText: String): Boolean {
        val entries = byDate[dateText]
            ?: entryDao.findByPracticeAndDate(practiceId, dateText).also { byDate[dateText] = it }
        return entries.answerSlot(slotId)
    }
}

/**
 * Plans the reminders of the next days from `practices` and `reminder_slots` into `reminder_occurrences`, and arms or
 * cancels their alarms. Safe to run at any time; every edit and every event that upsets alarms ends here.
 */
class OccurrencePlanner @Inject constructor(
    private val daos: Daos,
    private val alarms: ReminderAlarms,
    private val timeProvider: TimeProvider,
    @ResolveDeadlineHours private val resolveDeadlineHours: Long,
) {
    suspend fun replanAll() {
        val today = timeProvider.today()
        val zone = timeProvider.zone()
        val dates = (0..HORIZON_DAYS).map(today::plusDays)
        for (practice in daos.practiceDao.findAllSnapshot()) {
            planPractice(practice, dates, zone)
        }
    }

    private suspend fun planPractice(practice: PracticeEntity, dates: List<LocalDate>, zone: TimeZone) {
        if (practice.archived) {
            cancelAllFor(practice.id)
            return
        }
        val enabledSlots = daos.reminderSlotDao.findByPracticeId(practice.id).filter { it.enabled }
        cancelStaleArmedOccurrences(practice.id, enabledSlots.map { it.id }.toSet())

        val answered = AnsweredSlots(daos.entryDao, practice.id)
        for (slot in enabledSlots) {
            val plan = SlotPlan(practice.id, slot.id, slot.minuteOfDay, zone)
            dates.forEach { planDate(plan, it, answered) }
        }
    }

    private suspend fun planDate(plan: SlotPlan, date: LocalDate, answered: AnsweredSlots) {
        val dateText = date.toString()
        val existing = daos.reminderOccurrenceDao.findByPracticeSlotDate(plan.practiceId, plan.slotId, dateText)
        if (existing == null && answered.answers(plan.slotId, dateText)) return

        val scheduledAt = resolveOccurrenceInstant(date, plan.minuteOfDay, plan.zone)
        val moved = existing?.scheduledAtEpochMs != scheduledAt.toEpochMilliseconds()
        val past = scheduledAt <= timeProvider.now()
        // A reminder that already rang rings again only if its time was moved to later in the day; an
        // answered one is closed for good.
        val rings = existing == null || existing.state == OccurrenceState.ARMED ||
            (existing.state == OccurrenceState.FIRED && moved && !past)
        if (!rings) return

        // A time that had passed when it was set waits on Today for an answer, and never rings.
        val missedOnSetting = moved && past
        val occurrence = (existing ?: newOccurrence(plan, dateText)).copy(
            scheduledAtEpochMs = scheduledAt.toEpochMilliseconds(),
            resolveDeadlineMs = (scheduledAt + resolveDeadlineHours.hours).toEpochMilliseconds(),
            state = if (missedOnSetting) OccurrenceState.FIRED else OccurrenceState.ARMED,
            notifiedAtEpochMs = null,
        )
        if (existing != null && moved) alarms.cancel(existing.id)
        val id = daos.reminderOccurrenceDao.upsert(occurrence)
        if (!missedOnSetting) {
            val exact = alarms.schedule(id, occurrence.scheduledAtEpochMs)
            daos.reminderOccurrenceDao.updateExact(id, exact)
        }
    }

    private fun newOccurrence(plan: SlotPlan, dateText: String) = ReminderOccurrenceEntity(
        practiceId = plan.practiceId,
        slotId = plan.slotId,
        scheduledDate = dateText,
        scheduledAtEpochMs = 0,
        state = OccurrenceState.ARMED,
        resolveDeadlineMs = 0,
    )

    private suspend fun cancelAllFor(practiceId: Long) {
        daos.reminderOccurrenceDao.findByPracticeId(practiceId).forEach { alarms.cancel(it.id) }
        daos.reminderOccurrenceDao.deleteByPracticeId(practiceId)
    }

    private suspend fun cancelStaleArmedOccurrences(practiceId: Long, enabledSlotIds: Set<Long>) {
        daos.reminderOccurrenceDao.findByPracticeId(practiceId)
            .filter { it.state == OccurrenceState.ARMED && it.slotId !in enabledSlotIds }
            .forEach {
                alarms.cancel(it.id)
                daos.reminderOccurrenceDao.deleteById(it.id)
            }
    }
}
