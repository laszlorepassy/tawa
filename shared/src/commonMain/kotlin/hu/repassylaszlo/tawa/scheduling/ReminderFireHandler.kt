package hu.repassylaszlo.tawa.scheduling

import hu.repassylaszlo.tawa.core.data.dao.EntryDao
import hu.repassylaszlo.tawa.core.data.entity.ReminderOccurrenceEntity
import hu.repassylaszlo.tawa.core.data.mapper.practiceTypeOf
import hu.repassylaszlo.tawa.core.data.mapper.toDomain
import hu.repassylaszlo.tawa.core.time.TimeProvider
import hu.repassylaszlo.tawa.domain.model.DailyGoal
import hu.repassylaszlo.tawa.domain.progressOn
import java.time.LocalDate
import javax.inject.Inject

/** A reminder later than this, as after a phone that was off, only waits on Today. */
private const val MAX_DELAY_MS = 60 * 60 * 1000L

private const val STATE_ARMED = "ARMED"
private const val STATE_FIRED = "FIRED"
private const val STATE_SUPPRESSED = "SUPPRESSED"

/**
 * Decides whether a reminder still has to be posted: since it was armed, it may have been answered or the day's goal
 * met. It is then `SUPPRESSED`.
 */
class ReminderFireHandler @Inject constructor(
    private val daos: SchedulingDaos,
    private val entryDao: EntryDao,
    private val notices: ReminderNotices,
    private val timeProvider: TimeProvider,
) {
    /** `true` if it was posted. A [silent] one only stays open on Today. */
    suspend fun fire(occurrenceId: Long, silent: Boolean = false): Boolean {
        val occ = daos.reminderOccurrenceDao.findById(occurrenceId)?.takeIf { it.state == STATE_ARMED } ?: return false
        val practice = daos.practiceDao.findById(occ.practiceId) ?: return false
        if (alreadyAnswered(occ) || goalMet(practice.toDomain().goal, occ)) {
            daos.reminderOccurrenceDao.upsert(occ.copy(state = STATE_SUPPRESSED))
            return false
        }

        val now = timeProvider.now().toEpochMilli()
        val posted = !silent && now - occ.scheduledAtEpochMs <= MAX_DELAY_MS &&
            notices.postReminder(occ.id, practice.name, practiceTypeOf(practice.practiceType))
        // A blocked reminder is not `SUPPRESSED`, which is final: it stays open, so that Today still asks about it,
        // without a `notifiedAtEpochMs`.
        val notifiedAt = now.takeIf { posted }
        daos.reminderOccurrenceDao.upsert(occ.copy(state = STATE_FIRED, notifiedAtEpochMs = notifiedAt))
        return posted
    }

    private suspend fun alreadyAnswered(occ: ReminderOccurrenceEntity): Boolean =
        entryDao.findByPracticeAndDate(occ.practiceId, occ.scheduledDate).answerSlot(occ.slotId)

    /** The remaining reminder times of a day are opportunities: once its goal is met, they stay silent. */
    private suspend fun goalMet(goal: DailyGoal, occ: ReminderOccurrenceEntity): Boolean {
        val entries = entryDao.findByPracticeAndDate(occ.practiceId, occ.scheduledDate).map { it.toDomain() }
        return goal.progressOn(LocalDate.parse(occ.scheduledDate), entries).met
    }
}
