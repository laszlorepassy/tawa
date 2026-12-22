package hu.repassylaszlo.tawa.scheduling

import hu.repassylaszlo.tawa.core.data.entity.ReminderOccurrenceEntity
import hu.repassylaszlo.tawa.core.di.ResolveDeadlineHours
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject

private const val SECONDS_PER_HOUR = 3600L
/** How long a closed occurrence is kept. */
private const val KEPT_DAYS = 30L
private const val STATE_ARMED = "ARMED"
private const val STATE_RESOLVED = "RESOLVED"
private const val STATE_ABANDONED = "ABANDONED"

class OccurrenceResolver @Inject constructor(
    private val daos: SchedulingDaos,
    private val alarmScheduler: AlarmScheduler,
    @ResolveDeadlineHours private val resolveDeadlineHours: Long,
) {
    /**
     * Closes the occurrence after its deadline. Before that, one whose alarm should have fired is armed for now, and
     * one in the future for its own time.
     */
    suspend fun reconcile(now: Instant) {
        for (occ in daos.reminderOccurrenceDao.findUnresolved()) {
            val scheduledAt = Instant.ofEpochMilli(occ.scheduledAtEpochMs)
            val hardDeadline = scheduledAt.plusSeconds(resolveDeadlineHours * SECONDS_PER_HOUR)
            when {
                !hardDeadline.isAfter(now) -> forceResolve(occ)
                occ.state == STATE_ARMED && scheduledAt.isBefore(now) -> reArm(occ, now.toEpochMilli())
                occ.state == STATE_ARMED -> reArm(occ, occ.scheduledAtEpochMs)
                else -> Unit
            }
        }
    }

    /** Closes the occurrences of finished days, so they stop being rescanned, and drops the old closed ones. */
    suspend fun sweepMidnight(today: LocalDate) {
        for (occ in daos.reminderOccurrenceDao.findUnresolved()) {
            if (!LocalDate.parse(occ.scheduledDate).isBefore(today)) continue
            daos.reminderOccurrenceDao.upsert(occ.copy(state = STATE_RESOLVED))
        }
        daos.reminderOccurrenceDao.deleteClosedBefore(today.minusDays(KEPT_DAYS).toString())
    }

    /** Arms [occ]'s alarm for [atEpochMilli] and stores whether it is exact. */
    private suspend fun reArm(occ: ReminderOccurrenceEntity, atEpochMilli: Long) {
        val exact = alarmScheduler.schedule(occ.id, atEpochMilli)
        daos.reminderOccurrenceDao.updateExact(occ.id, exact)
    }

    private suspend fun forceResolve(occ: ReminderOccurrenceEntity) {
        alarmScheduler.cancel(occ.id)
        daos.reminderOccurrenceDao.upsert(occ.copy(state = STATE_ABANDONED))
    }
}
