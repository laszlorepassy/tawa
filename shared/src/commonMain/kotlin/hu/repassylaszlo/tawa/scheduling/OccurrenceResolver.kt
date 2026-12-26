package hu.repassylaszlo.tawa.scheduling

import hu.repassylaszlo.tawa.core.data.Daos
import hu.repassylaszlo.tawa.core.data.entity.OccurrenceState
import hu.repassylaszlo.tawa.core.data.entity.ReminderOccurrenceEntity
import hu.repassylaszlo.tawa.core.di.ResolveDeadlineHours
import hu.repassylaszlo.tawa.domain.minusDays
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

private const val SECONDS_PER_HOUR = 3600L
/** How long a closed occurrence is kept. */
private const val KEPT_DAYS = 30L

class OccurrenceResolver @Inject constructor(
    private val daos: Daos,
    private val alarms: ReminderAlarms,
    @ResolveDeadlineHours private val resolveDeadlineHours: Long,
) {
    /**
     * Closes the occurrence after its deadline. Before that, one whose alarm should have fired is armed for now, and
     * one in the future for its own time.
     */
    suspend fun reconcile(now: Instant) {
        for (occ in daos.reminderOccurrenceDao.findUnresolved()) {
            val scheduledAt = Instant.fromEpochMilliseconds(occ.scheduledAtEpochMs)
            val hardDeadline = scheduledAt.plus((resolveDeadlineHours * SECONDS_PER_HOUR).seconds)
            when {
                hardDeadline <= now -> forceResolve(occ)
                occ.state == OccurrenceState.ARMED && scheduledAt < now -> reArm(occ, now.toEpochMilliseconds())
                occ.state == OccurrenceState.ARMED -> reArm(occ, occ.scheduledAtEpochMs)
                else -> Unit
            }
        }
    }

    /** Closes the occurrences of finished days, so they stop being rescanned, and drops the old closed ones. */
    suspend fun sweepMidnight(today: LocalDate) {
        for (occ in daos.reminderOccurrenceDao.findUnresolved()) {
            if (LocalDate.parse(occ.scheduledDate) >= today) continue
            daos.reminderOccurrenceDao.upsert(occ.copy(state = OccurrenceState.RESOLVED))
        }
        daos.reminderOccurrenceDao.deleteClosedBefore(today.minusDays(KEPT_DAYS).toString())
    }

    /** Arms [occ]'s alarm for [atEpochMilli] and stores whether it is exact. */
    private suspend fun reArm(occ: ReminderOccurrenceEntity, atEpochMilli: Long) {
        val exact = alarms.schedule(occ.id, atEpochMilli)
        daos.reminderOccurrenceDao.updateExact(occ.id, exact)
    }

    private suspend fun forceResolve(occ: ReminderOccurrenceEntity) {
        alarms.cancel(occ.id)
        daos.reminderOccurrenceDao.upsert(occ.copy(state = OccurrenceState.ABANDONED))
    }
}
