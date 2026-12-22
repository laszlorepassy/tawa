package hu.repassylaszlo.tawa.scheduling

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import hu.repassylaszlo.tawa.core.data.dao.EntryDao
import hu.repassylaszlo.tawa.core.data.entity.ReminderOccurrenceEntity
import hu.repassylaszlo.tawa.core.data.mapper.practiceTypeOf
import hu.repassylaszlo.tawa.core.data.mapper.toDomain
import hu.repassylaszlo.tawa.core.time.TimeProvider
import hu.repassylaszlo.tawa.domain.model.DailyGoal
import hu.repassylaszlo.tawa.domain.progressOn
import hu.repassylaszlo.tawa.reminding.NotificationPoster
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
    private val notificationPoster: NotificationPoster,
    private val timeProvider: TimeProvider,
) {
    suspend fun fire(occurrenceId: Long) {
        val occ = daos.reminderOccurrenceDao.findById(occurrenceId) ?: return
        if (occ.state != STATE_ARMED) return
        val practice = daos.practiceDao.findById(occ.practiceId) ?: return
        if (alreadyAnswered(occ) || goalMet(practice.toDomain().goal, occ)) {
            daos.reminderOccurrenceDao.upsert(occ.copy(state = STATE_SUPPRESSED))
            return
        }

        val now = timeProvider.now().toEpochMilli()
        val posted = now - occ.scheduledAtEpochMs <= MAX_DELAY_MS &&
            notificationPoster.postReminder(occ.id, practice.name, practiceTypeOf(practice.practiceType))
        // A blocked reminder is not `SUPPRESSED`, which is final: it stays open, so that Today still asks about it,
        // without a `notifiedAtEpochMs`.
        val notifiedAt = now.takeIf { posted }
        daos.reminderOccurrenceDao.upsert(occ.copy(state = STATE_FIRED, notifiedAtEpochMs = notifiedAt))
    }

    private suspend fun alreadyAnswered(occ: ReminderOccurrenceEntity): Boolean =
        entryDao.findByPracticeAndDate(occ.practiceId, occ.scheduledDate).answerSlot(occ.slotId)

    /** The remaining reminder times of a day are opportunities: once its goal is met, they stay silent. */
    private suspend fun goalMet(goal: DailyGoal, occ: ReminderOccurrenceEntity): Boolean {
        val entries = entryDao.findByPracticeAndDate(occ.practiceId, occ.scheduledDate).map { it.toDomain() }
        return goal.progressOn(LocalDate.parse(occ.scheduledDate), entries).met
    }
}

/** The work [ReminderFireReceiver] enqueues; what it does is in [ReminderFireHandler]. */
@HiltWorker
class ReminderFireWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val handler: ReminderFireHandler,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val occurrenceId = inputData.getLong(KEY_OCCURRENCE_ID, NO_OCCURRENCE_ID)
        if (occurrenceId == NO_OCCURRENCE_ID) return Result.failure()
        handler.fire(occurrenceId)
        return Result.success()
    }

    companion object {
        const val KEY_OCCURRENCE_ID = "occurrenceId"
        private const val NO_OCCURRENCE_ID = -1L
    }
}
