package hu.repassylaszlo.tawa.scheduling

import hu.repassylaszlo.tawa.core.data.Daos
import hu.repassylaszlo.tawa.core.data.entity.OccurrenceState
import hu.repassylaszlo.tawa.core.data.entity.PracticeEntity
import hu.repassylaszlo.tawa.core.data.entity.ReminderOccurrenceEntity
import hu.repassylaszlo.tawa.core.data.mapper.practiceTypeOf
import hu.repassylaszlo.tawa.core.data.mapper.toDomain
import hu.repassylaszlo.tawa.core.time.TimeProvider
import hu.repassylaszlo.tawa.domain.model.DailyGoal
import hu.repassylaszlo.tawa.domain.progressOn
import hu.repassylaszlo.tawa.reminding.SittingStore
import javax.inject.Inject
import kotlinx.datetime.LocalDate

/** A reminder later than this, as after a phone that was off, only waits on Today. */
private const val MAX_DELAY_MS = 60 * 60 * 1000L

/** The longest sitting, by which one that waited for the end may be later still. */
private const val MAX_WAIT_MS = 180 * 60 * 1000L

/**
 * Decides whether a reminder still has to be posted: since it was armed, it may have been answered or the day's goal
 * met. It is then `SUPPRESSED`. One that comes due during a sitting stays armed, and is fired again after it: see
 * [hu.repassylaszlo.tawa.reminding.WaitingReminders].
 */
class ReminderFireHandler @Inject constructor(
    private val daos: Daos,
    private val notices: ReminderNotices,
    private val timeProvider: TimeProvider,
    private val sittings: SittingStore,
) {
    /** Whether it came due during a sitting. */
    fun hasWaited(occurrenceId: Long): Boolean = occurrenceId in sittings.waitingReminders

    /** `true` if it was posted. A [silent] one only stays open on Today. */
    suspend fun fire(occurrenceId: Long, silent: Boolean = false): Boolean {
        if (!silent && waits(occurrenceId)) return false
        val mayBeLate = MAX_DELAY_MS + if (hasWaited(occurrenceId)) MAX_WAIT_MS else 0
        sittings.forget(occurrenceId)
        val occ = daos.reminderOccurrenceDao.findById(occurrenceId)
            ?.takeIf { it.state == OccurrenceState.ARMED }
        val practice = occ?.let { daos.practiceDao.findById(it.practiceId) }
        fun isOnTime(at: Long) = timeProvider.now().toEpochMilliseconds() - at <= mayBeLate
        return occ != null && practice != null &&
            decide(occ, practice, mayPost = !silent && isOnTime(occ.scheduledAtEpochMs))
    }

    private suspend fun decide(occ: ReminderOccurrenceEntity, practice: PracticeEntity, mayPost: Boolean): Boolean {
        if (alreadyAnswered(occ) || goalMet(practice.toDomain().goal, occ)) {
            daos.reminderOccurrenceDao.upsert(occ.copy(state = OccurrenceState.SUPPRESSED))
            return false
        }

        val posted = mayPost && notices.postReminder(occ.id, practice.name, practiceTypeOf(practice.practiceType))
        // A blocked reminder is not `SUPPRESSED`, which is final: it stays open, so that Today still asks about it,
        // without a `notifiedAtEpochMs`.
        val notifiedAt = timeProvider.now().toEpochMilliseconds().takeIf { posted }
        daos.reminderOccurrenceDao.upsert(occ.copy(state = OccurrenceState.FIRED, notifiedAtEpochMs = notifiedAt))
        return posted
    }

    private fun waits(occurrenceId: Long): Boolean {
        if (sittings.running.value == null) return false
        sittings.hold(occurrenceId)
        // It may have ended just now, too early to have released this one.
        return sittings.running.value != null
    }

    private suspend fun alreadyAnswered(occ: ReminderOccurrenceEntity): Boolean =
        daos.entryDao.findByPracticeAndDate(occ.practiceId, occ.scheduledDate).answerSlot(occ.slotId)

    /** The remaining reminder times of a day are opportunities: once its goal is met, they stay silent. */
    private suspend fun goalMet(goal: DailyGoal, occ: ReminderOccurrenceEntity): Boolean {
        val entries = daos.entryDao.findByPracticeAndDate(occ.practiceId, occ.scheduledDate).map { it.toDomain() }
        return goal.progressOn(LocalDate.parse(occ.scheduledDate), entries).met
    }
}
